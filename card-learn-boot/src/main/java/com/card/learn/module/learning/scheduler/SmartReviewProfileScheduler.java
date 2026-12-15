package com.card.learn.module.learning.scheduler;

import com.card.learn.module.learning.mapper.BizStudyHistoryMapper;
import com.card.learn.module.learning.mapper.BizUserLearningProfileMapper;
import com.card.learn.module.learning.model.entity.BizUserLearningProfile;
import com.card.learn.module.learning.model.vo.HourBucketVO;
import com.card.learn.module.learning.service.impl.SmartReviewProfileSupport;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 用户学习习惯画像定时聚合：每天凌晨 02:30 聚合近 30 天学习记录，
 * 按小时桶统计最活跃的连续 2 小时窗口，回填 active_hour_start / active_hour_end。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class SmartReviewProfileScheduler {

    private static final int PROFILE_DAYS = 30;
    private static final int WINDOW_HOURS = 2;
    private static final int HOURS_PER_DAY = 24;

    private final BizStudyHistoryMapper studyHistoryMapper;

    private final BizUserLearningProfileMapper profileMapper;

    private final SmartReviewProfileSupport profileSupport;

    /**
     * 每天 02:30 聚合活跃时段画像
     */
    @Scheduled(cron = "0 30 2 * * ?")
    public void aggregateActiveHours() {
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime startTime = now.minusDays(PROFILE_DAYS);
        List<HourBucketVO> buckets = studyHistoryMapper.selectHourBucketsSince(startTime);
        if (buckets == null || buckets.isEmpty()) {
            log.info("用户活跃时段画像聚合：近 {} 天无学习记录，跳过", PROFILE_DAYS);
            return;
        }

        Map<Long, int[]> userHourCounts = collectHourCounts(buckets);
        int updated = 0;
        for (Map.Entry<Long, int[]> entry : userHourCounts.entrySet()) {
            int[] counts = entry.getValue();
            if (sumCounts(counts) <= 0) {
                continue;
            }
            int[] window = findBestWindow(counts);
            BizUserLearningProfile profile = profileSupport.getOrInitProfile(entry.getKey());
            profile.setActiveHourStart(Integer.valueOf(window[0]));
            profile.setActiveHourEnd(Integer.valueOf(window[1]));
            profile.setLastProfiledTime(now);
            profile.setUpdateTime(now);
            profileMapper.updateById(profile);
            updated++;
        }
        log.info("用户活跃时段画像聚合完成：用户数={}，更新画像={}", userHourCounts.size(), updated);
    }

    /**
     * 将小时桶记录归并到 userId -> 24 小时计数数组
     */
    private Map<Long, int[]> collectHourCounts(List<HourBucketVO> buckets) {
        Map<Long, int[]> userHourCounts = new LinkedHashMap<>();
        for (HourBucketVO bucket : buckets) {
            if (bucket == null || bucket.getUserId() == null || bucket.getHour() == null) {
                continue;
            }
            int hour = bucket.getHour().intValue();
            if (hour < 0 || hour >= HOURS_PER_DAY) {
                continue;
            }
            int[] counts = userHourCounts.get(bucket.getUserId());
            if (counts == null) {
                counts = new int[HOURS_PER_DAY];
                userHourCounts.put(bucket.getUserId(), counts);
            }
            long count = bucket.getStudyCount() == null ? 0L : bucket.getStudyCount().longValue();
            if (count <= 0L) {
                continue;
            }
            long merged = counts[hour] + count;
            counts[hour] = (int) Math.min(Integer.MAX_VALUE, merged);
        }
        return userHourCounts;
    }

    private int sumCounts(int[] counts) {
        int total = 0;
        for (int count : counts) {
            total += count;
        }
        return total;
    }

    /**
     * 查找最活跃的连续 2 小时窗口（跨零点环形），返回 [startHour, endHour]。
     * 并列时取最早的起始小时。
     */
    public static int[] findBestWindow(int[] hourCounts) {
        int bestStart = 0;
        long bestScore = -1L;
        for (int start = 0; start < HOURS_PER_DAY; start++) {
            long score = 0L;
            for (int offset = 0; offset < WINDOW_HOURS; offset++) {
                int hour = (start + offset) % HOURS_PER_DAY;
                if (hourCounts != null && hour < hourCounts.length && hourCounts[hour] > 0) {
                    score += hourCounts[hour];
                }
            }
            if (score > bestScore) {
                bestScore = score;
                bestStart = start;
            }
        }
        int endHour = (bestStart + WINDOW_HOURS) % HOURS_PER_DAY;
        return new int[]{bestStart, endHour};
    }
}
