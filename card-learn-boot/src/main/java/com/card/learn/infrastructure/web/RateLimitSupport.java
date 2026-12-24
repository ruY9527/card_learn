package com.card.learn.infrastructure.web;

import com.card.learn.module.system.service.ISysConfigService;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;
import java.util.regex.Pattern;

/**
 * 高成本接口轻量频控组件（v3.1，纯 Redis 7 计数 + 内存拦截统计，零新增中间件）
 * <p>Redis 异常时 fail-open 放行，不阻塞正常学习请求；可通过 sys_config 的 rate_limit_per_minute 覆盖阈值。</p>
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class RateLimitSupport {

    private static final String KEY_PREFIX = "rate:limit:";
    private static final String CONFIG_KEY = "rate_limit_per_minute";
    private static final int DEFAULT_LIMIT_PER_MINUTE = 20;
    private static final int MIN_LIMIT = 1;
    private static final int MAX_LIMIT = 500;
    private static final long WINDOW_SECONDS = 60L;
    private static final DateTimeFormatter MINUTE_FORMATTER = DateTimeFormatter.ofPattern("yyyyMMddHHmm");

    private static final Pattern TUTOR_MESSAGE = Pattern.compile("^/ai/tutor/sessions/[^/]+/messages$");
    private static final Pattern OCR_DRAFTS = Pattern.compile("^/ai/ocr/extract-to-drafts$");
    private static final Pattern GRADE_ESSAY = Pattern.compile("^/learning/exam/attempts/[^/]+/grade-essay$");

    private final StringRedisTemplate stringRedisTemplate;
    private final ISysConfigService sysConfigService;

    /** 每分钟触发拦截次数，按分钟分桶保留近 1 小时 */
    private final ConcurrentHashMap<String, AtomicLong> blockedBuckets = new ConcurrentHashMap<String, AtomicLong>();
    private final AtomicLong failOpenTotal = new AtomicLong();

    /** 返回命中的频控场景名，未命中返回 null */
    public String matchScene(String requestUri) {
        if (requestUri == null) {
            return null;
        }
        if (TUTOR_MESSAGE.matcher(requestUri).matches()) {
            return "ai:tutor:message";
        }
        if (OCR_DRAFTS.matcher(requestUri).matches()) {
            return "ai:ocr:drafts";
        }
        if (GRADE_ESSAY.matcher(requestUri).matches()) {
            return "exam:grade:essay";
        }
        return null;
    }

    /** 尝试获取一次请求配额，返回 true 表示放行 */
    public boolean tryAcquire(String scene, Long userId) {
        if (scene == null || scene.trim().isEmpty() || userId == null) {
            return true;
        }
        String key = KEY_PREFIX + scene + ":" + userId + ":" + LocalDateTime.now().format(MINUTE_FORMATTER);
        try {
            Long count = stringRedisTemplate.opsForValue().increment(key);
            if (count != null && count.longValue() == 1L) {
                stringRedisTemplate.expire(key, WINDOW_SECONDS, TimeUnit.SECONDS);
            }
            int limit = resolveLimitPerMinute();
            if (count != null && count.longValue() > limit) {
                recordBlock();
                return false;
            }
            return true;
        } catch (Exception e) {
            failOpenTotal.incrementAndGet();
            log.warn("频控组件不可用，fail-open 放行: scene={}, error={}", scene, e.getClass().getSimpleName());
            return true;
        }
    }

    /** 当前频控状态（阈值、近 1 小时拦截数、fail-open 次数） */
    public StatusVO getStatus() {
        List<String> protectedPaths = new ArrayList<String>();
        protectedPaths.add("/ai/tutor/sessions/*/messages");
        protectedPaths.add("/ai/ocr/extract-to-drafts");
        protectedPaths.add("/learning/exam/attempts/*/grade-essay");
        StatusVO vo = new StatusVO();
        vo.setLimitPerMinute(resolveLimitPerMinute());
        vo.setWindowSeconds((int) WINDOW_SECONDS);
        vo.setBlockedLast1Hour(blockedLast1Hour());
        vo.setFailOpenTotal(failOpenTotal.get());
        vo.setProtectedPaths(protectedPaths);
        return vo;
    }

    private int resolveLimitPerMinute() {
        try {
            String raw = sysConfigService.getConfigValue(CONFIG_KEY);
            if (raw != null && !raw.trim().isEmpty()) {
                int parsed = Integer.parseInt(raw.trim());
                if (parsed >= MIN_LIMIT && parsed <= MAX_LIMIT) {
                    return parsed;
                }
            }
        } catch (Exception e) {
            log.debug("读取频控配置失败，使用默认值: {}", CONFIG_KEY);
        }
        return DEFAULT_LIMIT_PER_MINUTE;
    }

    private void recordBlock() {
        String bucket = LocalDateTime.now().format(MINUTE_FORMATTER);
        AtomicLong counter = blockedBuckets.get(bucket);
        if (counter == null) {
            AtomicLong created = new AtomicLong();
            AtomicLong existing = blockedBuckets.putIfAbsent(bucket, created);
            counter = existing == null ? created : existing;
        }
        counter.incrementAndGet();
        pruneBuckets();
    }

    private int blockedLast1Hour() {
        pruneBuckets();
        int total = 0;
        for (AtomicLong counter : blockedBuckets.values()) {
            total += counter.get();
        }
        return total;
    }

    private void pruneBuckets() {
        String threshold = LocalDateTime.now().minusHours(1).format(MINUTE_FORMATTER);
        for (Map.Entry<String, AtomicLong> entry : blockedBuckets.entrySet()) {
            if (entry.getKey().compareTo(threshold) < 0) {
                blockedBuckets.remove(entry.getKey(), entry.getValue());
            }
        }
    }

    @Data
    public static class StatusVO {
        private int limitPerMinute;
        private int windowSeconds;
        private int blockedLast1Hour;
        private long failOpenTotal;
        private List<String> protectedPaths = new ArrayList<String>();
    }
}
