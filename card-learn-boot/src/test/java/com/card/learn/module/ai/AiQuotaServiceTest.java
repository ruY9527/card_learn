package com.card.learn.module.ai;

import com.card.learn.infrastructure.ai.LlmRuntimeConfig;
import com.card.learn.module.ai.mapper.BizAiUsageLogMapper;
import com.card.learn.module.ai.model.dto.AiUsageRecordDTO;
import com.card.learn.module.ai.model.entity.BizAiUsageLog;
import com.card.learn.module.ai.model.vo.AiQuotaVO;
import com.card.learn.module.ai.service.AiConfigService;
import com.card.learn.module.ai.service.impl.AiQuotaServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * AiQuotaService 单元测试：Redis 原子自增配额校验、配额归还与使用日志落库。
 */
@ExtendWith(MockitoExtension.class)
class AiQuotaServiceTest {

    @Mock
    private StringRedisTemplate stringRedisTemplate;

    @Mock
    private ValueOperations<String, String> valueOperations;

    @Mock
    private AiConfigService aiConfigService;

    @Mock
    private BizAiUsageLogMapper usageLogMapper;

    private AiQuotaServiceImpl quotaService;

    @BeforeEach
    void setUp() {
        quotaService = new AiQuotaServiceImpl(stringRedisTemplate, aiConfigService, usageLogMapper);
        lenient().when(stringRedisTemplate.opsForValue()).thenReturn(valueOperations);
    }

    private void mockQuota(int dailyQuota) {
        LlmRuntimeConfig config = new LlmRuntimeConfig();
        config.setEnabled(true);
        config.setDailyUserQuota(dailyQuota);
        when(aiConfigService.getRuntimeConfig()).thenReturn(config);
    }

    private String todayKey(Long userId) {
        String day = LocalDate.now().format(DateTimeFormatter.ofPattern("yyyyMMdd"));
        return "ai:quota:" + userId + ":" + day;
    }

    @Test
    void tryConsume_firstCallIncrementsAndSetsExpire() {
        mockQuota(20);
        String key = todayKey(7L);
        when(valueOperations.increment(key)).thenReturn(1L);

        boolean allowed = quotaService.tryConsume(7L);

        assertTrue(allowed);
        verify(stringRedisTemplate).expire(key, 48L, TimeUnit.HOURS);
        verify(valueOperations, never()).decrement(key);
    }

    @Test
    void tryConsume_withinQuota_doesNotResetExpire() {
        mockQuota(20);
        String key = todayKey(7L);
        when(valueOperations.increment(key)).thenReturn(5L);

        assertTrue(quotaService.tryConsume(7L));
        verify(stringRedisTemplate, never()).expire(any(), anyLong(), any(TimeUnit.class));
        verify(valueOperations, never()).decrement(key);
    }

    @Test
    void tryConsume_exceededQuota_rollsBackAndRejects() {
        mockQuota(2);
        String key = todayKey(7L);
        when(valueOperations.increment(key)).thenReturn(3L);

        boolean allowed = quotaService.tryConsume(7L);

        assertFalse(allowed);
        verify(valueOperations).decrement(key);
        verify(stringRedisTemplate, never()).expire(any(), anyLong(), any(TimeUnit.class));
    }

    @Test
    void tryConsume_unlimitedQuota_neverRejects() {
        mockQuota(0);
        String key = todayKey(7L);
        when(valueOperations.increment(key)).thenReturn(999L);

        assertTrue(quotaService.tryConsume(7L));
        verify(valueOperations, never()).decrement(key);
    }

    @Test
    void tryConsume_nullUser_returnsFalseWithoutRedis() {
        assertFalse(quotaService.tryConsume(null));
        verify(stringRedisTemplate, never()).opsForValue();
    }

    @Test
    void refund_decrementsAndRepairsNegativeCounter() {
        String key = todayKey(7L);
        when(valueOperations.decrement(key)).thenReturn(4L);
        quotaService.refund(7L);
        verify(valueOperations, never()).increment(key);

        when(valueOperations.decrement(key)).thenReturn(-1L);
        quotaService.refund(7L);
        verify(valueOperations).increment(key);
    }

    @Test
    void refund_nullUser_noop() {
        quotaService.refund(null);
        verify(valueOperations, never()).decrement(any());
    }

    @Test
    void getUsedToday_parsesRedisValue() {
        String key = todayKey(7L);
        when(valueOperations.get(key)).thenReturn("6");
        assertEquals(6, quotaService.getUsedToday(7L));

        when(valueOperations.get(key)).thenReturn(null);
        assertEquals(0, quotaService.getUsedToday(7L));

        when(valueOperations.get(key)).thenReturn("not-a-number");
        assertEquals(0, quotaService.getUsedToday(7L));

        assertEquals(0, quotaService.getUsedToday(null));
    }

    @Test
    void getQuotaInfo_computesRemaining() {
        mockQuota(20);
        when(valueOperations.get(todayKey(7L))).thenReturn("5");

        AiQuotaVO vo = quotaService.getQuotaInfo(7L);

        assertTrue(vo.getEnabled());
        assertEquals(20, vo.getDailyQuota());
        assertEquals(5, vo.getUsedToday());
        assertEquals(15, vo.getRemainingToday());
    }

    @Test
    void getQuotaInfo_unlimitedMarksRemainingNegativeOne() {
        mockQuota(0);
        when(valueOperations.get(todayKey(7L))).thenReturn("8");

        AiQuotaVO vo = quotaService.getQuotaInfo(7L);

        assertEquals(-1, vo.getRemainingToday());
        assertEquals(8, vo.getUsedToday());
    }

    @Test
    void getQuotaInfo_usedExceedsQuota_remainingClampedToZero() {
        mockQuota(2);
        when(valueOperations.get(todayKey(7L))).thenReturn("9");

        AiQuotaVO vo = quotaService.getQuotaInfo(7L);
        assertEquals(0, vo.getRemainingToday());
    }

    @Test
    void recordUsage_persistsLogWithDefaultsAndTruncation() {
        AiUsageRecordDTO record = new AiUsageRecordDTO();
        record.setUserId(7L);
        record.setScene("FEYNMAN");
        StringBuilder longError = new StringBuilder();
        for (int i = 0; i < 300; i++) {
            longError.append('x');
        }
        record.setErrorMsg(longError.toString());
        record.setSuccess(Boolean.FALSE);
        record.setCacheHit(Boolean.TRUE);
        record.setLatencyMs(123);

        quotaService.recordUsage(record);

        ArgumentCaptor<BizAiUsageLog> captor = ArgumentCaptor.forClass(BizAiUsageLog.class);
        verify(usageLogMapper).insert(captor.capture());
        BizAiUsageLog saved = captor.getValue();
        assertEquals(7L, saved.getUserId().longValue());
        assertEquals("FEYNMAN", saved.getScene());
        assertEquals(0, saved.getPromptTokens().intValue());
        assertEquals(0, saved.getCompletionTokens().intValue());
        assertEquals(0, saved.getTotalTokens().intValue());
        assertEquals(123, saved.getLatencyMs().intValue());
        assertEquals(1, saved.getCacheHit().intValue());
        assertEquals(0, saved.getSuccess().intValue());
        assertEquals(250, saved.getErrorMsg().length());
        assertTrue(saved.getCardId() == null);
        assertTrue(saved.getCreateTime() != null);
    }

    @Test
    void recordUsage_defaultsWhenFieldsMissing() {
        AiUsageRecordDTO record = new AiUsageRecordDTO();

        quotaService.recordUsage(record);

        ArgumentCaptor<BizAiUsageLog> captor = ArgumentCaptor.forClass(BizAiUsageLog.class);
        verify(usageLogMapper).insert(captor.capture());
        BizAiUsageLog saved = captor.getValue();
        assertEquals(0L, saved.getUserId().longValue());
        assertEquals("UNKNOWN", saved.getScene());
        assertEquals(1, saved.getSuccess().intValue());
        assertEquals(0, saved.getCacheHit().intValue());
    }

    @Test
    void recordUsage_swallowsPersistenceError() {
        doThrow(new RuntimeException("db down")).when(usageLogMapper).insert(any(BizAiUsageLog.class));
        AiUsageRecordDTO record = new AiUsageRecordDTO();
        record.setUserId(7L);
        record.setScene("EXPLAIN");

        quotaService.recordUsage(record);
        verify(usageLogMapper).insert(any(BizAiUsageLog.class));
    }

    @Test
    void recordUsage_null_noop() {
        quotaService.recordUsage(null);
        verify(usageLogMapper, never()).insert(any(BizAiUsageLog.class));
    }

    @Test
    void tryConsume_whenQuotaConfigFails_treatsAsUnlimited() {
        when(aiConfigService.getRuntimeConfig()).thenThrow(new RuntimeException("config error"));
        when(valueOperations.increment(todayKey(7L))).thenReturn(1L);

        assertTrue(quotaService.tryConsume(7L));
    }
}
