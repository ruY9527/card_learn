package com.card.learn.module.ai.service.impl;

import com.card.learn.common.constant.AppMessages;
import com.card.learn.common.exception.BusinessException;
import com.card.learn.infrastructure.ai.LlmChatRequest;
import com.card.learn.infrastructure.ai.LlmChatResponse;
import com.card.learn.infrastructure.ai.LlmRuntimeConfig;
import com.card.learn.infrastructure.ai.OpenAiCompatibleClient;
import com.card.learn.infrastructure.security.SecurityUtils;
import com.card.learn.module.ai.mapper.AiRelatedCardMapper;
import com.card.learn.module.ai.mapper.BizAiFeynmanRecordMapper;
import com.card.learn.module.ai.model.dto.AiCompareDTO;
import com.card.learn.module.ai.model.dto.AiExplainDTO;
import com.card.learn.module.ai.model.dto.AiFeynmanDTO;
import com.card.learn.module.ai.model.entity.BizAiFeynmanRecord;
import com.card.learn.module.ai.model.entity.BizCardAiCache;
import com.card.learn.module.ai.model.vo.AiCompanionVO;
import com.card.learn.module.ai.model.vo.AiQuotaVO;
import com.card.learn.module.ai.model.vo.FeynmanRecordVO;
import com.card.learn.module.ai.service.AiCompanionService;
import com.card.learn.module.ai.service.AiConfigService;
import com.card.learn.module.ai.service.AiQuotaService;
import com.card.learn.module.ai.support.AiCompanionCacheSupport;
import com.card.learn.module.ai.support.AiFeynmanResultParser;
import com.card.learn.module.ai.support.AiPromptTemplates;
import com.card.learn.module.ai.support.ContentHashUtil;
import com.card.learn.module.ai.support.RagContextRetriever;
import com.card.learn.module.content.model.entity.BizCard;
import com.card.learn.module.content.service.IBizCardService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * AI 伴学助教服务实现
 */
@Service
@RequiredArgsConstructor
public class AiCompanionServiceImpl implements AiCompanionService {

    private static final String ACTION_EXPLAIN = "EXPLAIN";
    private static final String ACTION_COMPARE = "COMPARE";
    private static final String SCENE_EXPLAIN = "EXPLAIN";
    private static final String SCENE_COMPARE = "COMPARE";
    private static final String SCENE_FEYNMAN = "FEYNMAN";
    private static final int RELATED_LIMIT = 3;
    private static final int DEFAULT_HISTORY_LIMIT = 10;
    private static final int MAX_HISTORY_LIMIT = 50;
    private static final int MAX_RELATED_BACK_LENGTH = 800;
    private static final int USER_ANSWER_MIN_LENGTH = 10;
    private static final int USER_ANSWER_MAX_LENGTH = 1000;

    private final IBizCardService cardService;
    private final AiRelatedCardMapper relatedCardMapper;
    private final BizAiFeynmanRecordMapper feynmanRecordMapper;
    private final AiConfigService aiConfigService;
    private final AiQuotaService aiQuotaService;
    private final OpenAiCompatibleClient llmClient;
    private final AiFeynmanResultParser feynmanResultParser;
    private final AiCompanionCacheSupport cacheSupport;
    private final RagContextRetriever ragContextRetriever;
    private final SecurityUtils securityUtils;

    @Override
    public AiCompanionVO explain(AiExplainDTO dto) {
        Long userId = requireUserId();
        if (dto == null || dto.getCardId() == null) {
            throw new BusinessException(AppMessages.CARD_NOT_FOUND);
        }
        BizCard card = loadCard(dto.getCardId());
        String contentHash = ContentHashUtil.hashCard(card.getFrontContent(), card.getBackContent());
        boolean forceRefresh = Boolean.TRUE.equals(dto.getForceRefresh()) && securityUtils.isAdmin();
        if (!forceRefresh) {
            BizCardAiCache cached = cacheSupport.findValidCache(card.getCardId(), ACTION_EXPLAIN, contentHash);
            if (cached != null) {
                cacheSupport.recordUsage(userId, SCENE_EXPLAIN, card.getCardId(), cached.getModelName(),
                        null, 0L, true, true, null);
                return buildCompanionVO(card.getCardId(), ACTION_EXPLAIN, cached.getResultMarkdown(),
                        cached.getModelName(), true, contentHash, null);
            }
        }
        LlmRuntimeConfig config = aiConfigService.getRequiredRuntimeConfig();
        consumeQuota(userId);
        long start = System.currentTimeMillis();
        LlmChatResponse response = null;
        RagContextRetriever.RagBundle rag = ragContextRetriever.retrieve(userId, card.getCardId());
        String userPrompt = AiPromptTemplates.explainUserPrompt(card.getFrontContent(), card.getBackContent());
        if (rag.getContextText() != null && !rag.getContextText().isEmpty()) {
            userPrompt = userPrompt + "\n\n【相关知识上下文（供溯源与关联讲解参考）】\n" + rag.getContextText();
        }
        try {
            response = llmClient.chat(config, LlmChatRequest.of(config.getModel(),
                    AiPromptTemplates.EXPLAIN_SYSTEM_PROMPT,
                    userPrompt,
                    config.getMaxTokens()));
            String markdown = requireContent(response);
            String modelName = resolveModelName(response, config);
            cacheSupport.upsertCache(card.getCardId(), ACTION_EXPLAIN, contentHash, markdown, null, modelName);
            cacheSupport.recordUsage(userId, SCENE_EXPLAIN, card.getCardId(), modelName, response,
                    System.currentTimeMillis() - start, false, true, null);
            AiCompanionVO vo = buildCompanionVO(card.getCardId(), ACTION_EXPLAIN, markdown, modelName, false, contentHash, null);
            vo.setRagSources(rag.getSources());
            return vo;
        } catch (RuntimeException e) {
            handleFailure(userId, SCENE_EXPLAIN, card.getCardId(), config.getModel(), response, start, e);
            throw e;
        }
    }

    @Override
    public AiCompanionVO compare(AiCompareDTO dto) {
        Long userId = requireUserId();
        if (dto == null || dto.getCardId() == null) {
            throw new BusinessException(AppMessages.CARD_NOT_FOUND);
        }
        BizCard card = loadCard(dto.getCardId());
        String contentHash = ContentHashUtil.hashCard(card.getFrontContent(), card.getBackContent());
        BizCardAiCache cached = cacheSupport.findValidCache(card.getCardId(), ACTION_COMPARE, contentHash);
        if (cached != null) {
            cacheSupport.recordUsage(userId, SCENE_COMPARE, card.getCardId(), cached.getModelName(),
                    null, 0L, true, true, null);
            return buildCompanionVO(card.getCardId(), ACTION_COMPARE, cached.getResultMarkdown(),
                    cached.getModelName(), true, contentHash, parseIds(cached.getRelatedCardIds()));
        }
        LlmRuntimeConfig config = aiConfigService.getRequiredRuntimeConfig();
        consumeQuota(userId);
        long start = System.currentTimeMillis();
        LlmChatResponse response = null;
        try {
            List<BizCard> related = findRelatedCards(card);
            String relatedText = buildRelatedCardsText(related);
            response = llmClient.chat(config, LlmChatRequest.of(config.getModel(),
                    AiPromptTemplates.COMPARE_SYSTEM_PROMPT,
                    AiPromptTemplates.compareUserPrompt(card.getFrontContent(), card.getBackContent(), relatedText),
                    config.getMaxTokens()));
            String markdown = requireContent(response);
            String modelName = resolveModelName(response, config);
            List<Long> relatedIds = extractIds(related);
            String relatedIdsText = joinIds(relatedIds);
            cacheSupport.upsertCache(card.getCardId(), ACTION_COMPARE, contentHash, markdown, relatedIdsText, modelName);
            cacheSupport.recordUsage(userId, SCENE_COMPARE, card.getCardId(), modelName, response,
                    System.currentTimeMillis() - start, false, true, null);
            return buildCompanionVO(card.getCardId(), ACTION_COMPARE, markdown, modelName, false, contentHash, relatedIds);
        } catch (RuntimeException e) {
            handleFailure(userId, SCENE_COMPARE, card.getCardId(), config.getModel(), response, start, e);
            throw e;
        }
    }

    @Override
    public FeynmanRecordVO feynman(AiFeynmanDTO dto) {
        Long userId = requireUserId();
        if (dto == null || dto.getCardId() == null) {
            throw new BusinessException(AppMessages.CARD_NOT_FOUND);
        }
        String answer = dto.getUserAnswer() == null ? "" : dto.getUserAnswer().trim();
        if (answer.length() < USER_ANSWER_MIN_LENGTH || answer.length() > USER_ANSWER_MAX_LENGTH) {
            throw new BusinessException(AppMessages.AI_USER_ANSWER_INVALID);
        }
        BizCard card = loadCard(dto.getCardId());
        LlmRuntimeConfig config = aiConfigService.getRequiredRuntimeConfig();
        consumeQuota(userId);
        long start = System.currentTimeMillis();
        LlmChatResponse response = null;
        try {
            response = llmClient.chat(config, LlmChatRequest.of(config.getModel(),
                    AiPromptTemplates.FEYNMAN_SYSTEM_PROMPT,
                    AiPromptTemplates.feynmanUserPrompt(card.getFrontContent(), card.getBackContent(), answer),
                    config.getMaxTokens()));
            AiFeynmanResultParser.FeynmanParseResult parsed = feynmanResultParser.parse(response.getContent());
            BizAiFeynmanRecord record = new BizAiFeynmanRecord();
            record.setUserId(userId);
            record.setCardId(card.getCardId());
            record.setUserAnswer(answer);
            record.setScore(parsed.getScore());
            record.setAccuracyScore(parsed.getAccuracyScore());
            record.setCompletenessScore(parsed.getCompletenessScore());
            record.setFeedbackMarkdown(parsed.getFeedbackMarkdown());
            record.setSuggestedStatus(parsed.getSuggestedStatus());
            record.setCreateTime(LocalDateTime.now());
            feynmanRecordMapper.insert(record);
            cacheSupport.recordUsage(userId, SCENE_FEYNMAN, card.getCardId(),
                    resolveModelName(response, config), response,
                    System.currentTimeMillis() - start, false, true, null);
            return toFeynmanVO(record);
        } catch (RuntimeException e) {
            handleFailure(userId, SCENE_FEYNMAN, card.getCardId(), config.getModel(), response, start, e);
            throw e;
        }
    }

    @Override
    public List<FeynmanRecordVO> feynmanHistory(Long cardId, Integer limit) {
        Long userId = requireUserId();
        if (cardId == null) {
            throw new BusinessException(AppMessages.CARD_NOT_FOUND);
        }
        int safeLimit = DEFAULT_HISTORY_LIMIT;
        if (limit != null && limit > 0) {
            safeLimit = Math.min(limit, MAX_HISTORY_LIMIT);
        }
        List<BizAiFeynmanRecord> records = feynmanRecordMapper.selectHistory(userId, cardId, safeLimit);
        List<FeynmanRecordVO> result = new ArrayList<>();
        if (records == null) {
            return result;
        }
        for (BizAiFeynmanRecord record : records) {
            result.add(toFeynmanVO(record));
        }
        return result;
    }

    @Override
    public AiQuotaVO quota() {
        return aiQuotaService.getQuotaInfo(requireUserId());
    }

    // ==================== 私有辅助 ====================

    private Long requireUserId() {
        Long userId = securityUtils.getCurrentUserId();
        if (userId == null) {
            throw new BusinessException(AppMessages.PLEASE_LOGIN_FIRST);
        }
        return userId;
    }

    private BizCard loadCard(Long cardId) {
        BizCard card = cardService.getById(cardId);
        if (card == null) {
            throw new BusinessException(AppMessages.CARD_NOT_FOUND);
        }
        return card;
    }

    private void consumeQuota(Long userId) {
        if (!aiQuotaService.tryConsume(userId)) {
            throw new BusinessException(AppMessages.AI_QUOTA_EXCEEDED);
        }
    }

    private String requireContent(LlmChatResponse response) {
        if (response == null || response.getContent() == null || response.getContent().trim().isEmpty()) {
            throw new BusinessException(AppMessages.AI_CALL_FAILED);
        }
        return response.getContent().trim();
    }

    private String resolveModelName(LlmChatResponse response, LlmRuntimeConfig config) {
        if (response != null && response.getModel() != null && !response.getModel().trim().isEmpty()) {
            return response.getModel();
        }
        return config.getModel();
    }

    private void handleFailure(Long userId, String scene, Long cardId, String modelName,
                               LlmChatResponse response, long start, RuntimeException e) {
        aiQuotaService.refund(userId);
        cacheSupport.recordUsage(userId, scene, cardId, modelName, response,
                System.currentTimeMillis() - start, false, false, e.getMessage());
    }

    private List<BizCard> findRelatedCards(BizCard card) {
        List<BizCard> related = relatedCardMapper.selectRelatedBySharedTags(
                card.getCardId(), card.getSubjectId(), RELATED_LIMIT);
        if (related == null || related.isEmpty()) {
            related = relatedCardMapper.selectRelatedBySubject(
                    card.getSubjectId(), card.getCardId(), RELATED_LIMIT);
        }
        return related == null ? new ArrayList<BizCard>() : related;
    }

    private String buildRelatedCardsText(List<BizCard> related) {
        if (related == null || related.isEmpty()) {
            return "（暂无同科目关联卡片，请基于学科常识与最易混淆的相关概念进行对比）\n";
        }
        StringBuilder builder = new StringBuilder();
        int index = 1;
        for (BizCard card : related) {
            builder.append("【关联卡片").append(index).append("】\n")
                    .append("问题：").append(nullSafe(card.getFrontContent())).append("\n")
                    .append("答案：").append(truncate(nullSafe(card.getBackContent()), MAX_RELATED_BACK_LENGTH))
                    .append("\n");
            index++;
        }
        return builder.toString();
    }

    private List<Long> extractIds(List<BizCard> related) {
        List<Long> ids = new ArrayList<>();
        if (related == null) {
            return ids;
        }
        for (BizCard card : related) {
            if (card != null && card.getCardId() != null) {
                ids.add(card.getCardId());
            }
        }
        return ids;
    }

    private String joinIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return null;
        }
        StringBuilder builder = new StringBuilder();
        for (int i = 0; i < ids.size(); i++) {
            if (i > 0) {
                builder.append(',');
            }
            builder.append(ids.get(i));
        }
        return builder.toString();
    }

    private List<Long> parseIds(String raw) {
        List<Long> ids = new ArrayList<>();
        if (raw == null || raw.trim().isEmpty()) {
            return ids;
        }
        String[] parts = raw.split(",");
        for (String part : parts) {
            String trimmed = part.trim();
            if (trimmed.isEmpty()) {
                continue;
            }
            try {
                ids.add(Long.valueOf(trimmed));
            } catch (NumberFormatException ignored) {
                // 忽略非法ID片段
            }
        }
        return ids;
    }

    private AiCompanionVO buildCompanionVO(Long cardId, String actionType, String markdown, String modelName,
                                           boolean cacheHit, String contentHash, List<Long> relatedIds) {
        AiCompanionVO vo = new AiCompanionVO();
        vo.setCardId(cardId);
        vo.setActionType(actionType);
        vo.setResultMarkdown(markdown);
        vo.setModelName(modelName);
        vo.setCacheHit(cacheHit);
        vo.setContentHash(contentHash);
        vo.setRelatedCardIds(relatedIds == null ? new ArrayList<Long>() : relatedIds);
        return vo;
    }

    private FeynmanRecordVO toFeynmanVO(BizAiFeynmanRecord record) {
        FeynmanRecordVO vo = new FeynmanRecordVO();
        vo.setId(record.getId());
        vo.setCardId(record.getCardId());
        vo.setUserAnswer(record.getUserAnswer());
        vo.setScore(record.getScore());
        vo.setAccuracyScore(record.getAccuracyScore());
        vo.setCompletenessScore(record.getCompletenessScore());
        vo.setFeedbackMarkdown(record.getFeedbackMarkdown());
        vo.setSuggestedStatus(record.getSuggestedStatus());
        vo.setCreateTime(record.getCreateTime());
        return vo;
    }

    private String nullSafe(String value) {
        return value == null ? "" : value;
    }

    private String truncate(String value, int maxLength) {
        if (value.length() <= maxLength) {
            return value;
        }
        return value.substring(0, maxLength) + "...";
    }
}
