package com.card.learn.module.learning.algorithm;

import com.card.learn.module.learning.model.entity.BizUserProgress;

import java.time.LocalDate;

/**
 * 复习进度联动更新工具：在 SM-2 评分后维护 failStreak / lastQuality /
 * predictedForgetDate / lastReviewInterval（v1.5 智能复习）。
 */
public final class SmartReviewProgressUtil {

    private SmartReviewProgressUtil() {
    }

    private static final int QUALITY_FAIL_THRESHOLD = 3;
    private static final double FORGET_FACTOR = 1.2;

    /**
     * 回填智能复习扩展字段
     *
     * @param progress     进度实体（新建或已存在）
     * @param quality      本次 SM-2 质量评分 0-5
     * @param intervalDays 本次计算出的复习间隔天数
     * @param today        当前日期
     */
    public static void apply(BizUserProgress progress, Integer quality, Integer intervalDays, LocalDate today) {
        if (progress == null) {
            return;
        }
        int safeQuality = quality == null ? 0 : quality;
        int safeInterval = intervalDays == null || intervalDays < 0 ? 0 : intervalDays;
        int currentFailStreak = progress.getFailStreak() == null ? 0 : progress.getFailStreak();
        progress.setFailStreak(safeQuality < QUALITY_FAIL_THRESHOLD ? currentFailStreak + 1 : 0);
        progress.setLastQuality(safeQuality);
        progress.setLastReviewInterval(safeInterval);
        LocalDate baseDate = today == null ? LocalDate.now() : today;
        long forgetDays = Math.max(1L, Math.round(safeInterval * FORGET_FACTOR));
        progress.setPredictedForgetDate(baseDate.plusDays(forgetDays));
    }
}
