package com.card.learn.module.ai.support;

import com.card.learn.infrastructure.ai.LlmChatResponse;
import com.card.learn.module.ai.mapper.BizCardAiCacheMapper;
import com.card.learn.module.ai.model.dto.AiUsageRecordDTO;
import com.card.learn.module.ai.model.entity.BizCardAiCache;
import com.card.learn.module.ai.service.AiQuotaService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;

/**
 * AI 伴学缓存与调用日志辅助组件：
 * - 读取缓存时校验 content_hash，不一致视为失效；
 * - 写入缓存（存在则更新，不存在则新增）；
 * - 统一记录 AI 调用日志（Token / 耗时 / 缓存命中 / 成功失败）。
 */
@Component
@RequiredArgsConstructor
public class AiCompanionCacheSupport {

    private final BizCardAiCacheMapper cacheMapper;
    private final AiQuotaService aiQuotaService;

    /**
     * 查询有效缓存：仅当 content_hash 一致且结果非空时视为命中
     */
    public BizCardAiCache findValidCache(Long cardId, String actionType, String contentHash) {
        if (cardId == null || actionType == null || contentHash == null) {
            return null;
        }
        BizCardAiCache cache = cacheMapper.selectByCardAndAction(cardId, actionType);
        if (cache == null || cache.getResultMarkdown() == null
                || cache.getResultMarkdown().trim().isEmpty()) {
            return null;
        }
        if (!contentHash.equals(cache.getContentHash())) {
            return null;
        }
        return cache;
    }

    /**
     * 写入或更新共享缓存
     */
    public void upsertCache(Long cardId, String actionType, String contentHash, String resultMarkdown,
                            String relatedCardIds, String modelName) {
        LocalDateTime now = LocalDateTime.now();
        BizCardAiCache existing = cacheMapper.selectByCardAndAction(cardId, actionType);
        if (existing != null) {
            existing.setContentHash(contentHash);
            existing.setResultMarkdown(resultMarkdown);
            existing.setRelatedCardIds(relatedCardIds);
            existing.setModelName(modelName);
            existing.setUpdateTime(now);
            cacheMapper.updateById(existing);
            return;
        }
        BizCardAiCache cache = new BizCardAiCache();
        cache.setCardId(cardId);
        cache.setActionType(actionType);
        cache.setContentHash(contentHash);
        cache.setResultMarkdown(resultMarkdown);
        cache.setRelatedCardIds(relatedCardIds);
        cache.setModelName(modelName);
        cache.setCreateTime(now);
        cache.setUpdateTime(now);
        cacheMapper.insert(cache);
    }

    /**
     * 记录 AI 调用日志
     */
    public void recordUsage(Long userId, String scene, Long cardId, String modelName,
                            LlmChatResponse response, long latencyMs, boolean cacheHit,
                            boolean success, String errorMsg) {
        recordUsage(userId, scene, cardId, null, false, modelName, response, latencyMs, cacheHit, success, errorMsg);
    }

    /**
     * 记录 AI 调用日志（v7.0：支持记录命中的模型档案ID及是否发生主备故障转移）
     */
    public void recordUsage(Long userId, String scene, Long cardId, Long profileId, boolean fallbackUsed,
                            String modelName, LlmChatResponse response, long latencyMs, boolean cacheHit,
                            boolean success, String errorMsg) {
        AiUsageRecordDTO record = new AiUsageRecordDTO();
        record.setUserId(userId);
        record.setScene(scene);
        record.setCardId(cardId);
        record.setProfileId(profileId);
        record.setFallbackUsed(fallbackUsed);
        record.setModelName(modelName);
        if (response != null) {
            record.setPromptTokens(response.getPromptTokens());
            record.setCompletionTokens(response.getCompletionTokens());
            record.setTotalTokens(response.getTotalTokens());
        }
        record.setLatencyMs((int) Math.min(Integer.MAX_VALUE, Math.max(0L, latencyMs)));
        record.setCacheHit(cacheHit);
        record.setSuccess(success);
        record.setErrorMsg(errorMsg);
        aiQuotaService.recordUsage(record);
    }
}
