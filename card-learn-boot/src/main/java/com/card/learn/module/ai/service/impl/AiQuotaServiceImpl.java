package com.card.learn.module.ai.service.impl;

import com.card.learn.infrastructure.ai.LlmRuntimeConfig;
import com.card.learn.module.ai.mapper.BizAiUsageLogMapper;
import com.card.learn.module.ai.model.dto.AiUsageRecordDTO;
import com.card.learn.module.ai.model.entity.BizAiUsageLog;
import com.card.learn.module.ai.model.vo.AiQuotaVO;
import com.card.learn.module.ai.service.AiConfigService;
import com.card.learn.module.ai.service.AiQuotaService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.concurrent.TimeUnit;

/**
 * AI 每日配额与调用审计服务实现。
 * 使用 StringRedisTemplate 保证计数器为纯数字字符串，可被 Redis INCR 原子自增。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AiQuotaServiceImpl implements AiQuotaService {

    private static final String QUOTA_KEY_PREFIX = "ai:quota:";
    private static final DateTimeFormatter DAY_FORMATTER = DateTimeFormatter.ofPattern("yyyyMMdd");
    private static final long QUOTA_TTL_HOURS = 48L;
    private static final int ERROR_MSG_MAX_LENGTH = 250;

    private final StringRedisTemplate stringRedisTemplate;
    private final AiConfigService aiConfigService;
    private final BizAiUsageLogMapper usageLogMapper;

    @Override
    public boolean tryConsume(Long userId) {
        if (userId == null) {
            return false;
        }
        int dailyQuota = resolveDailyQuota();
        String key = buildQuotaKey(userId);
        Long current = stringRedisTemplate.opsForValue().increment(key);
        if (current == null) {
            current = 1L;
        }
        if (current == 1L) {
            stringRedisTemplate.expire(key, QUOTA_TTL_HOURS, TimeUnit.HOURS);
        }
        if (dailyQuota > 0 && current > dailyQuota) {
            stringRedisTemplate.opsForValue().decrement(key);
            return false;
        }
        return true;
    }

    @Override
    public void refund(Long userId) {
        if (userId == null) {
            return;
        }
        String key = buildQuotaKey(userId);
        Long current = stringRedisTemplate.opsForValue().decrement(key);
        if (current != null && current < 0L) {
            // 防御性兜底：避免出现负数计数
            stringRedisTemplate.opsForValue().increment(key);
        }
    }

    @Override
    public int getUsedToday(Long userId) {
        if (userId == null) {
            return 0;
        }
        String value = stringRedisTemplate.opsForValue().get(buildQuotaKey(userId));
        if (value == null || value.trim().isEmpty()) {
            return 0;
        }
        try {
            return Math.max(0, Integer.parseInt(value.trim()));
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    @Override
    public AiQuotaVO getQuotaInfo(Long userId) {
        LlmRuntimeConfig config = aiConfigService.getRuntimeConfig();
        int dailyQuota = config.getDailyUserQuota();
        int used = getUsedToday(userId);
        AiQuotaVO vo = new AiQuotaVO();
        vo.setEnabled(config.isEnabled());
        vo.setDailyQuota(dailyQuota);
        vo.setUsedToday(used);
        // dailyQuota <= 0 表示不限制，remainingToday 返回 -1
        vo.setRemainingToday(dailyQuota <= 0 ? -1 : Math.max(0, dailyQuota - used));
        return vo;
    }

    @Override
    public void recordUsage(AiUsageRecordDTO record) {
        if (record == null) {
            return;
        }
        try {
            BizAiUsageLog entity = new BizAiUsageLog();
            entity.setUserId(record.getUserId() == null ? 0L : record.getUserId());
            entity.setScene(record.getScene() == null ? "UNKNOWN" : record.getScene());
            entity.setCardId(record.getCardId());
            entity.setModelName(record.getModelName());
            entity.setPromptTokens(safeInt(record.getPromptTokens()));
            entity.setCompletionTokens(safeInt(record.getCompletionTokens()));
            entity.setTotalTokens(safeInt(record.getTotalTokens()));
            entity.setLatencyMs(safeInt(record.getLatencyMs()));
            entity.setCacheHit(Boolean.TRUE.equals(record.getCacheHit()) ? 1 : 0);
            entity.setSuccess(record.getSuccess() == null || record.getSuccess() ? 1 : 0);
            String errorMsg = record.getErrorMsg();
            if (errorMsg != null) {
                entity.setErrorMsg(errorMsg.length() > ERROR_MSG_MAX_LENGTH
                        ? errorMsg.substring(0, ERROR_MSG_MAX_LENGTH) : errorMsg);
            }
            entity.setCreateTime(LocalDateTime.now());
            usageLogMapper.insert(entity);
        } catch (Exception e) {
            log.warn("写入 AI 调用日志失败: {}", e.getClass().getSimpleName());
        }
    }

    /**
     * 配额 Redis Key：ai:quota:{userId}:{yyyyMMdd}
     */
    public String buildQuotaKey(Long userId) {
        return QUOTA_KEY_PREFIX + userId + ":" + LocalDate.now().format(DAY_FORMATTER);
    }

    private int resolveDailyQuota() {
        try {
            return aiConfigService.getRuntimeConfig().getDailyUserQuota();
        } catch (Exception e) {
            return 0;
        }
    }

    private int safeInt(Integer value) {
        return value == null ? 0 : value;
    }
}
