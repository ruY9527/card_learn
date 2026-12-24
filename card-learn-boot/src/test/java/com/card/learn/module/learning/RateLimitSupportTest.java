package com.card.learn.module.learning;

import com.card.learn.infrastructure.web.RateLimitSupport;
import com.card.learn.module.system.service.ISysConfigService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

/**
 * v3.1 高成本接口频控组件单测：放行、超阈值拦截、Redis 异常 fail-open
 */
@ExtendWith(MockitoExtension.class)
class RateLimitSupportTest {

    @Mock private StringRedisTemplate stringRedisTemplate;
    @Mock private ValueOperations<String, String> valueOperations;
    @Mock private ISysConfigService sysConfigService;

    private RateLimitSupport support() {
        return new RateLimitSupport(stringRedisTemplate, sysConfigService);
    }

    @Test
    void matchesProtectedEndpointsOnly() {
        RateLimitSupport support = support();
        assertEquals("ai:tutor:message", support.matchScene("/ai/tutor/sessions/12/messages"));
        assertEquals("ai:ocr:drafts", support.matchScene("/ai/ocr/extract-to-drafts"));
        assertEquals("exam:grade:essay", support.matchScene("/learning/exam/attempts/9/grade-essay"));
        assertNull(support.matchScene("/learning/study"));
        assertNull(support.matchScene("/ai/tutor/sessions"));
    }

    @Test
    void allowsRequestsWithinConfiguredLimit() {
        when(stringRedisTemplate.opsForValue()).thenReturn(valueOperations);
        when(valueOperations.increment(anyString())).thenReturn(1L, 2L);
        when(sysConfigService.getConfigValue("rate_limit_per_minute")).thenReturn("2");

        RateLimitSupport support = support();
        assertTrue(support.tryAcquire("ai:tutor:message", 7L));
        assertTrue(support.tryAcquire("ai:tutor:message", 7L));
        assertEquals(0, support.getStatus().getBlockedLast1Hour());
    }

    @Test
    void blocksWhenExceedingLimitAndRecordsBlockedCount() {
        when(stringRedisTemplate.opsForValue()).thenReturn(valueOperations);
        when(valueOperations.increment(anyString())).thenReturn(1L, 2L, 3L);
        when(sysConfigService.getConfigValue("rate_limit_per_minute")).thenReturn("2");

        RateLimitSupport support = support();
        assertTrue(support.tryAcquire("ai:ocr:drafts", 7L));
        assertTrue(support.tryAcquire("ai:ocr:drafts", 7L));
        assertFalse(support.tryAcquire("ai:ocr:drafts", 7L));
        assertEquals(1, support.getStatus().getBlockedLast1Hour());
        assertEquals(2, support.getStatus().getLimitPerMinute());
    }

    @Test
    void failsOpenWhenRedisUnavailable() {
        when(stringRedisTemplate.opsForValue()).thenThrow(new IllegalStateException("redis down"));
        when(sysConfigService.getConfigValue(anyString())).thenReturn(null);

        RateLimitSupport support = support();
        assertTrue(support.tryAcquire("exam:grade:essay", 7L));
        assertEquals(20, support.getStatus().getLimitPerMinute());
        assertEquals(1L, support.getStatus().getFailOpenTotal());
        assertEquals(0, support.getStatus().getBlockedLast1Hour());
    }

    @Test
    void allowsAnonymousAndUnknownSceneWithoutRedis() {
        RateLimitSupport support = support();
        assertTrue(support.tryAcquire("ai:tutor:message", null));
        assertTrue(support.tryAcquire(null, 7L));
    }
}
