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
import com.card.learn.module.ai.support.AiCompanionFormatSupport;
import com.card.learn.module.ai.support.AiFeynmanResultParser;
import com.card.learn.module.ai.support.AiPromptTemplates;
import com.card.learn.module.ai.support.ContentHashUtil;
import com.card.learn.module.ai.support.RagContextRetriever;
import com.card.learn.module.content.model.entity.BizCard;
import com.card.learn.module.content.model.entity.BizCardResource;
import com.card.learn.module.content.service.IBizCardResourceService;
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
    private static final int USER_ANSWER_MIN_LENGTH = 10;
    private static final int USER_ANSWER_MAX_LENGTH = 1000;

    private final IBizCardService cardService;
    private final IBizCardResourceService cardResourceService;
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
        String contentHash = ContentHashUtil.hashCardWithResources(
                card.getFrontContent(), card.getBackContent(), buildPublicResourcesDigest(card.getCardId()));
        boolean forceRefresh = Boolean.TRUE.equals(dto.getForceRefresh()) && securityUtils.isAdmin();
        if (!forceRefresh) {
            BizCardAiCache cached = cacheSupport.findValidCache(card.getCardId(), ACTION_EXPLAIN, contentHash);
            if (cached != null) {
                cacheSupport.recordUsage(userId, SCENE_EXPLAIN, card.getCardId(), cached.getModelName(),
                        null, 0L, true, true, null);
                return AiCompanionFormatSupport.buildCompanionVO(card.getCardId(), ACTION_EXPLAIN,
                        cached.getResultMarkdown(), cached.getModelName(), true, contentHash, null);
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
                    AiPromptTemplates.EXPLAIN_SYSTEM_PROMPT, userPrompt, config.getMaxTokens()));
            String markdown = requireContent(response);
            String modelName = resolveModelName(response, config);
            cacheSupport.upsertCache(card.getCardId(), ACTION_EXPLAIN, contentHash, markdown, null, modelName);
            cacheSupport.recordUsage(userId, SCENE_EXPLAIN, card.getCardId(), modelName, response,
                    System.currentTimeMillis() - start, false, true, null);
            AiCompanionVO vo = AiCompanionFormatSupport.buildCompanionVO(card.getCardId(), ACTION_EXPLAIN,
                    markdown, modelName, false, contentHash, null);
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
        String contentHash = ContentHashUtil.hashCardWithResources(
                card.getFrontContent(), card.getBackContent(), buildPublicResourcesDigest(card.getCardId()));
        BizCardAiCache cached = cacheSupport.findValidCache(card.getCardId(), ACTION_COMPARE, contentHash);
        if (cached != null) {
            cacheSupport.recordUsage(userId, SCENE_COMPARE, card.getCardId(), cached.getModelName(),
                    null, 0L, true, true, null);
            return AiCompanionFormatSupport.buildCompanionVO(card.getCardId(), ACTION_COMPARE,
                    cached.getResultMarkdown(), cached.getModelName(), true, contentHash,
                    AiCompanionFormatSupport.parseIds(cached.getRelatedCardIds()));
        }
        LlmRuntimeConfig config = aiConfigService.getRequiredRuntimeConfig();
        consumeQuota(userId);
        long start = System.currentTimeMillis();
        LlmChatResponse response = null;
        try {
            List<BizCard> related = findRelatedCards(card);
            String relatedText = AiCompanionFormatSupport.buildRelatedCardsText(related);
            response = llmClient.chat(config, LlmChatRequest.of(config.getModel(),
                    AiPromptTemplates.COMPARE_SYSTEM_PROMPT,
                    AiPromptTemplates.compareUserPrompt(card.getFrontContent(), card.getBackContent(), relatedText),
                    config.getMaxTokens()));
            String markdown = requireContent(response);
            String modelName = resolveModelName(response, config);
            List<Long> relatedIds = AiCompanionFormatSupport.extractIds(related);
            cacheSupport.upsertCache(card.getCardId(), ACTION_COMPARE, contentHash, markdown,
                    AiCompanionFormatSupport.joinIds(relatedIds), modelName);
            cacheSupport.recordUsage(userId, SCENE_COMPARE, card.getCardId(), modelName, response,
                    System.currentTimeMillis() - start, false, true, null);
            return AiCompanionFormatSupport.buildCompanionVO(card.getCardId(), ACTION_COMPARE,
                    markdown, modelName, false, contentHash, relatedIds);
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
            return AiCompanionFormatSupport.toFeynmanVO(record);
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
        int safeLimit = (limit != null && limit > 0) ? Math.min(limit, MAX_HISTORY_LIMIT) : DEFAULT_HISTORY_LIMIT;
        List<BizAiFeynmanRecord> records = feynmanRecordMapper.selectHistory(userId, cardId, safeLimit);
        List<FeynmanRecordVO> result = new ArrayList<FeynmanRecordVO>();
        if (records != null) {
            for (BizAiFeynmanRecord record : records) {
                result.add(AiCompanionFormatSupport.toFeynmanVO(record));
            }
        }
        return result;
    }

    @Override
    public AiQuotaVO quota() {
        return aiQuotaService.getQuotaInfo(requireUserId());
    }

    private String buildPublicResourcesDigest(Long cardId) {
        if (cardId == null || cardResourceService == null) {
            return "";
        }
        try {
            List<BizCardResource> rows = cardResourceService.listVisibleEntities(cardId, null);
            if (rows == null || rows.isEmpty()) {
                return "";
            }
            StringBuilder sb = new StringBuilder();
            for (BizCardResource r : rows) {
                sb.append(r.getUrl() == null ? "" : r.getUrl()).append('|')
                        .append(r.getExtractedSummary() == null ? "" : r.getExtractedSummary()).append('\n');
            }
            return sb.toString();
        } catch (Exception ignored) {
            return "";
        }
    }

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
}
