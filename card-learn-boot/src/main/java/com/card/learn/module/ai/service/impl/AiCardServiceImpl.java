package com.card.learn.module.ai.service.impl;

import com.card.learn.common.constant.AppMessages;
import com.card.learn.common.exception.BusinessException;
import com.card.learn.infrastructure.ai.LlmChatRequest;
import com.card.learn.infrastructure.ai.LlmChatResponse;
import com.card.learn.infrastructure.ai.LlmRuntimeConfig;
import com.card.learn.infrastructure.ai.OpenAiCompatibleClient;
import com.card.learn.infrastructure.security.SecurityUtils;
import com.card.learn.module.ai.mapper.BizAiUsageLogMapper;
import com.card.learn.module.ai.model.dto.AiCardDTO;
import com.card.learn.module.ai.model.dto.AiConvertV2DTO;
import com.card.learn.module.ai.model.dto.AiUsageRecordDTO;
import com.card.learn.module.ai.model.vo.AiUsageDailyVO;
import com.card.learn.module.ai.model.vo.AiUsageStatsVO;
import com.card.learn.module.ai.model.vo.AiUsageSummaryVO;
import com.card.learn.module.ai.service.AiCardService;
import com.card.learn.module.ai.service.AiConfigService;
import com.card.learn.module.ai.service.AiQuotaService;
import com.card.learn.module.ai.support.AiCardJsonParser;
import com.card.learn.module.ai.support.AiCardQualityValidator;
import com.card.learn.module.ai.support.AiPromptTemplates;
import com.card.learn.module.content.model.entity.BizCard;
import com.card.learn.module.content.model.entity.BizCardDraft;
import com.card.learn.module.content.model.entity.BizCardTag;
import com.card.learn.module.content.model.entity.BizTag;
import com.card.learn.module.content.service.IBizCardDraftService;
import com.card.learn.module.content.service.IBizCardService;
import com.card.learn.module.content.service.IBizCardTagService;
import com.card.learn.module.content.service.IBizTagService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * AI 卡片服务实现
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AiCardServiceImpl implements AiCardService {

    private static final int MAX_PARAGRAPHS = 5;
    private static final int FRONT_PREVIEW_LENGTH = 20;
    private static final int DEFAULT_DIFFICULTY = 3;
    private static final int MAX_CONTENT_LENGTH = 20000;
    private static final int DEFAULT_MAX_CARDS = 15;
    private static final int MAX_CARDS_LIMIT = 30;
    private static final int CARD_MIN_MAX_TOKENS = 4096;
    private static final int CARD_MAX_MAX_TOKENS = 8192;
    private static final String MODE_RULE = "RULE";
    private static final String SAVE_TARGET_PUBLISHED = "PUBLISHED";
    private static final String SAVE_TARGET_AUDIT = "AUDIT";
    private static final String SCENE_CONVERT = "CONVERT";

    private final IBizCardService cardService;
    private final IBizTagService tagService;
    private final IBizCardTagService cardTagService;
    private final IBizCardDraftService draftService;
    private final AiConfigService aiConfigService;
    private final AiQuotaService aiQuotaService;
    private final OpenAiCompatibleClient llmClient;
    private final AiCardJsonParser cardJsonParser;
    private final AiCardQualityValidator qualityValidator;
    private final SecurityUtils securityUtils;
    private final BizAiUsageLogMapper usageLogMapper;

    @Override
    public List<AiCardDTO> convertText(String content) {
        List<AiCardDTO> result = new ArrayList<>();
        if (content == null || content.trim().isEmpty()) {
            return result;
        }

        String[] paragraphs = content.split("\n\n");
        for (int i = 0; i < paragraphs.length && i < MAX_PARAGRAPHS; i++) {
            String paragraph = paragraphs[i].trim();
            if (paragraph.isEmpty()) {
                continue;
            }
            AiCardDTO card = new AiCardDTO();
            if (paragraph.contains("?") || paragraph.contains("？")) {
                String[] parts = paragraph.split("[?？]");
                card.setFrontContent(parts[0] + "?");
                card.setBackContent(parts.length > 1 ? parts[1].trim() : AppMessages.AI_REFER_TEXTBOOK);
            } else {
                card.setFrontContent("什么是"
                        + paragraph.substring(0, Math.min(FRONT_PREVIEW_LENGTH, paragraph.length())) + "?");
                card.setBackContent(paragraph);
            }
            card.setDifficultyLevel(DEFAULT_DIFFICULTY);
            card.setTags(Arrays.asList(AppMessages.AI_GENERATED));
            result.add(card);
        }
        return result;
    }

    @Override
    public List<AiCardDTO> convertTextV2(AiConvertV2DTO dto) {
        if (dto == null || dto.getContent() == null || dto.getContent().trim().isEmpty()) {
            throw new BusinessException(AppMessages.AI_CONTENT_REQUIRED);
        }
        String content = dto.getContent().trim();
        if (content.length() > MAX_CONTENT_LENGTH) {
            throw new BusinessException(AppMessages.AI_CONTENT_TOO_LONG);
        }
        int maxCards = clamp(dto.getMaxCards() == null ? DEFAULT_MAX_CARDS : dto.getMaxCards(), 1, MAX_CARDS_LIMIT);
        String mode = dto.getMode() == null ? "LLM" : dto.getMode().trim().toUpperCase();
        if (MODE_RULE.equals(mode)) {
            return qualityValidator.processBatch(convertText(content), maxCards);
        }
        return convertByLlm(content, maxCards);
    }

    /**
     * 两阶段 LLM 抽卡：Pass1 原子考点提纲 → Pass2 结构化卡片 JSON → 规则质检
     */
    private List<AiCardDTO> convertByLlm(String content, int maxCards) {
        LlmRuntimeConfig config = aiConfigService.getRequiredRuntimeConfig();
        Long userId = securityUtils.getCurrentUserId();
        long start = System.currentTimeMillis();
        int promptTokens = 0;
        int completionTokens = 0;
        int totalTokens = 0;
        int requestMaxTokens = resolveCardMaxTokens(config);
        try {
            LlmChatResponse outlineResp = llmClient.chat(config, LlmChatRequest.of(
                    config.getModel(),
                    AiPromptTemplates.OUTLINE_SYSTEM_PROMPT,
                    AiPromptTemplates.outlineUserPrompt(content, maxCards),
                    requestMaxTokens));
            promptTokens += safeInt(outlineResp.getPromptTokens());
            completionTokens += safeInt(outlineResp.getCompletionTokens());
            totalTokens += safeInt(outlineResp.getTotalTokens());

            LlmChatResponse cardResp = llmClient.chat(config, LlmChatRequest.of(
                    config.getModel(),
                    AiPromptTemplates.CARD_SYSTEM_PROMPT,
                    AiPromptTemplates.cardUserPrompt(content, outlineResp.getContent(), maxCards),
                    requestMaxTokens));
            promptTokens += safeInt(cardResp.getPromptTokens());
            completionTokens += safeInt(cardResp.getCompletionTokens());
            totalTokens += safeInt(cardResp.getTotalTokens());

            List<AiCardDTO> parsed = cardJsonParser.parseCards(cardResp.getContent());
            List<AiCardDTO> result = qualityValidator.processBatch(parsed, maxCards);
            recordConvertUsage(userId, config.getModel(), promptTokens, completionTokens,
                    totalTokens, System.currentTimeMillis() - start, true, null);
            return result;
        } catch (RuntimeException e) {
            recordConvertUsage(userId, config.getModel(), promptTokens, completionTokens,
                    totalTokens, System.currentTimeMillis() - start, false, e.getMessage());
            throw e;
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void batchSaveCards(Long subjectId, List<AiCardDTO> cards) {
        batchSaveCards(subjectId, cards, SAVE_TARGET_PUBLISHED);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void batchSaveCards(Long subjectId, List<AiCardDTO> cards, String saveTarget) {
        if (cards == null || cards.isEmpty()) {
            return;
        }
        String target = (saveTarget == null || saveTarget.trim().isEmpty())
                ? SAVE_TARGET_PUBLISHED : saveTarget.trim().toUpperCase();
        if (!SAVE_TARGET_PUBLISHED.equals(target) && !SAVE_TARGET_AUDIT.equals(target)) {
            throw new BusinessException(AppMessages.AI_BATCH_TARGET_INVALID);
        }
        Map<String, Long> tagIdMap = resolveTagIds(cards);
        if (SAVE_TARGET_AUDIT.equals(target)) {
            saveDraftCards(subjectId, cards, tagIdMap);
            return;
        }
        savePublishedCards(subjectId, cards, tagIdMap);
    }

    @Override
    public AiUsageStatsVO getUsageStats() {
        LocalDate today = LocalDate.now();
        LocalDateTime todayStart = today.atStartOfDay();
        LocalDateTime tomorrowStart = today.plusDays(1).atStartOfDay();
        LocalDateTime weekStart = today.minusDays(6).atStartOfDay();

        AiUsageSummaryVO todaySummary = defaultSummary(usageLogMapper.selectUsageSummary(todayStart, tomorrowStart));
        AiUsageSummaryVO weekSummary = defaultSummary(usageLogMapper.selectUsageSummary(weekStart, tomorrowStart));
        List<AiUsageDailyVO> daily = usageLogMapper.selectDailyUsage(weekStart, tomorrowStart);

        AiUsageStatsVO stats = new AiUsageStatsVO();
        stats.setToday(todaySummary);
        stats.setLast7Days(weekSummary);
        stats.setTodayTokens(todaySummary.getTotalTokens());
        stats.setTodayRequests(todaySummary.getRequestCount());
        stats.setTodayCacheHits(todaySummary.getCacheHits());
        stats.setLast7DayTokens(weekSummary.getTotalTokens());
        stats.setLast7DayRequests(weekSummary.getRequestCount());
        stats.setLast7DayCacheHits(weekSummary.getCacheHits());
        stats.setDaily(daily == null ? new ArrayList<AiUsageDailyVO>() : daily);
        return stats;
    }

    private void savePublishedCards(Long subjectId, List<AiCardDTO> cards, Map<String, Long> tagIdMap) {
        for (AiCardDTO cardDto : cards) {
            BizCard card = new BizCard();
            card.setSubjectId(subjectId);
            card.setFrontContent(cardDto.getFrontContent());
            card.setBackContent(cardDto.getBackContent());
            card.setDifficultyLevel(cardDto.getDifficultyLevel());
            cardService.save(card);
            saveCardTags(card.getCardId(), cardDto.getTags(), tagIdMap);
        }
    }

    private void saveDraftCards(Long subjectId, List<AiCardDTO> cards, Map<String, Long> tagIdMap) {
        Long createBy = securityUtils.getCurrentUserId();
        for (AiCardDTO cardDto : cards) {
            BizCardDraft draft = new BizCardDraft();
            draft.setSubjectId(subjectId);
            draft.setFrontContent(cardDto.getFrontContent());
            draft.setBackContent(cardDto.getBackContent());
            draft.setDifficultyLevel(cardDto.getDifficultyLevel());
            draft.setCreateBy(createBy);
            draft.setAuditStatus("0");
            draft.setTagIds(buildTagIdsJson(cardDto.getTags(), tagIdMap));
            draft.setCreateTime(LocalDateTime.now());
            draftService.save(draft);
        }
    }

    private void saveCardTags(Long cardId, List<String> tags, Map<String, Long> tagIdMap) {
        if (tags == null) {
            return;
        }
        for (String tagName : tags) {
            Long tagId = tagIdMap.get(tagName);
            if (tagId == null) {
                continue;
            }
            BizCardTag cardTag = new BizCardTag();
            cardTag.setCardId(cardId);
            cardTag.setTagId(tagId);
            cardTagService.save(cardTag);
        }
    }

    private String buildTagIdsJson(List<String> tags, Map<String, Long> tagIdMap) {
        if (tags == null || tags.isEmpty()) {
            return null;
        }
        StringBuilder builder = new StringBuilder("[");
        boolean first = true;
        for (String tagName : tags) {
            Long tagId = tagIdMap.get(tagName);
            if (tagId == null) {
                continue;
            }
            if (!first) {
                builder.append(',');
            }
            builder.append(tagId);
            first = false;
        }
        if (first) {
            return null;
        }
        builder.append(']');
        return builder.toString();
    }

    /**
     * 批量查询/创建标签，返回标签名到标签ID的映射，避免逐卡逐标签查询
     */
    private Map<String, Long> resolveTagIds(List<AiCardDTO> cards) {
        Set<String> tagNames = new LinkedHashSet<>();
        for (AiCardDTO card : cards) {
            if (card.getTags() != null) {
                tagNames.addAll(card.getTags());
            }
        }

        Map<String, Long> tagIdMap = new HashMap<>();
        if (tagNames.isEmpty()) {
            return tagIdMap;
        }

        List<BizTag> existing = tagService.lambdaQuery()
                .in(BizTag::getTagName, tagNames)
                .list();
        existing.forEach(tag -> tagIdMap.put(tag.getTagName(), tag.getTagId()));

        for (String tagName : tagNames) {
            if (tagIdMap.containsKey(tagName)) {
                continue;
            }
            BizTag tag = new BizTag();
            tag.setTagName(tagName);
            tagService.save(tag);
            tagIdMap.put(tagName, tag.getTagId());
        }
        return tagIdMap;
    }

    private void recordConvertUsage(Long userId, String modelName, int promptTokens, int completionTokens,
                                    int totalTokens, long latencyMs, boolean success, String errorMsg) {
        AiUsageRecordDTO record = new AiUsageRecordDTO();
        record.setUserId(userId);
        record.setScene(SCENE_CONVERT);
        record.setModelName(modelName);
        record.setPromptTokens(promptTokens);
        record.setCompletionTokens(completionTokens);
        record.setTotalTokens(totalTokens);
        record.setLatencyMs((int) Math.min(Integer.MAX_VALUE, latencyMs));
        record.setCacheHit(Boolean.FALSE);
        record.setSuccess(success);
        record.setErrorMsg(errorMsg);
        aiQuotaService.recordUsage(record);
    }

    private int resolveCardMaxTokens(LlmRuntimeConfig config) {
        int configured = config.getMaxTokens();
        if (configured < CARD_MIN_MAX_TOKENS) {
            return CARD_MIN_MAX_TOKENS;
        }
        if (configured > CARD_MAX_MAX_TOKENS) {
            return CARD_MAX_MAX_TOKENS;
        }
        return configured;
    }

    private AiUsageSummaryVO defaultSummary(AiUsageSummaryVO summary) {
        if (summary == null) {
            summary = new AiUsageSummaryVO();
        }
        if (summary.getRequestCount() == null) {
            summary.setRequestCount(0L);
        }
        if (summary.getCacheHits() == null) {
            summary.setCacheHits(0L);
        }
        if (summary.getPromptTokens() == null) {
            summary.setPromptTokens(0L);
        }
        if (summary.getCompletionTokens() == null) {
            summary.setCompletionTokens(0L);
        }
        if (summary.getTotalTokens() == null) {
            summary.setTotalTokens(0L);
        }
        return summary;
    }

    private int clamp(int value, int min, int max) {
        if (value < min) {
            return min;
        }
        return Math.min(value, max);
    }

    private int safeInt(Integer value) {
        return value == null ? 0 : value;
    }
}
