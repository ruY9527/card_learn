package com.card.learn.module.learning.algorithm;

import java.time.Duration;
import java.time.LocalDateTime;

/**
 * 智能复习四维优先级计算器（纯计算组件，无外部依赖，便于单元测试）。
 * <p>
 * priorityScore = clamp(0.40 * S_overdue + 0.25 * S_weak + 0.15 * S_difficulty + 0.20 * S_sprint, 0, 100)
 * </p>
 */
public final class SmartReviewPriorityCalculator {

    private SmartReviewPriorityCalculator() {
    }

    private static final double WEIGHT_OVERDUE = 0.40;
    private static final double WEIGHT_WEAK = 0.25;
    private static final double WEIGHT_DIFFICULTY = 0.15;
    private static final double WEIGHT_SPRINT = 0.20;

    public static final String RISK_HIGH = "HIGH";
    public static final String RISK_MEDIUM = "MEDIUM";
    public static final String RISK_LOW = "LOW";

    private static final double RISK_HIGH_THRESHOLD = 70.0;
    private static final double RISK_MEDIUM_THRESHOLD = 45.0;

    private static final double OVERDUE_NOT_DUE_MAX = 30.0;
    private static final double OVERDUE_BASE = 50.0;
    private static final double OVERDUE_EXTRA_MAX = 50.0;

    private static final double WEAK_FAIL_STEP = 25.0;
    private static final double WEAK_ACTIVE_BONUS = 30.0;
    private static final double WEAK_LOW_EASE_BONUS = 20.0;
    private static final double LOW_EASE_THRESHOLD = 2.0;

    private static final double SPRINT_WITHIN_30 = 100.0;
    private static final double SPRINT_WITHIN_90 = 65.0;
    private static final double SPRINT_FAR = 30.0;

    private static final double SPRINT_DAYS_CRITICAL = 30.0;
    private static final double SPRINT_DAYS_WARNING = 90.0;

    private static final int DIFFICULTY_MIN = 1;
    private static final int DIFFICULTY_MAX = 5;

    /**
     * 优先级计算输入
     */
    public static class PriorityInput {

        private LocalDateTime nextReviewTime;
        private Integer lastReviewInterval;
        private Integer failStreak;
        private Double easeFactor;
        private Boolean activeWeakPoint;
        private Integer difficultyLevel;
        private Integer daysToExam;

        public LocalDateTime getNextReviewTime() {
            return nextReviewTime;
        }

        public void setNextReviewTime(LocalDateTime nextReviewTime) {
            this.nextReviewTime = nextReviewTime;
        }

        public Integer getLastReviewInterval() {
            return lastReviewInterval;
        }

        public void setLastReviewInterval(Integer lastReviewInterval) {
            this.lastReviewInterval = lastReviewInterval;
        }

        public Integer getFailStreak() {
            return failStreak;
        }

        public void setFailStreak(Integer failStreak) {
            this.failStreak = failStreak;
        }

        public Double getEaseFactor() {
            return easeFactor;
        }

        public void setEaseFactor(Double easeFactor) {
            this.easeFactor = easeFactor;
        }

        public Boolean getActiveWeakPoint() {
            return activeWeakPoint;
        }

        public void setActiveWeakPoint(Boolean activeWeakPoint) {
            this.activeWeakPoint = activeWeakPoint;
        }

        public Integer getDifficultyLevel() {
            return difficultyLevel;
        }

        public void setDifficultyLevel(Integer difficultyLevel) {
            this.difficultyLevel = difficultyLevel;
        }

        public Integer getDaysToExam() {
            return daysToExam;
        }

        public void setDaysToExam(Integer daysToExam) {
            this.daysToExam = daysToExam;
        }
    }

    /**
     * 优先级计算结果（含各维度得分与风险等级）
     */
    public static class PriorityResult {

        private double priorityScore;
        private double overdueScore;
        private double weakScore;
        private double difficultyScore;
        private double sprintScore;
        private long overdueDays;
        private String riskLevel;

        public double getPriorityScore() {
            return priorityScore;
        }

        public double getOverdueScore() {
            return overdueScore;
        }

        public double getWeakScore() {
            return weakScore;
        }

        public double getDifficultyScore() {
            return difficultyScore;
        }

        public double getSprintScore() {
            return sprintScore;
        }

        public long getOverdueDays() {
            return overdueDays;
        }

        public String getRiskLevel() {
            return riskLevel;
        }
    }

    /**
     * 计算单张卡片的四维优先级
     */
    public static PriorityResult calculate(PriorityInput input, LocalDateTime now) {
        PriorityInput source = input == null ? new PriorityInput() : input;
        LocalDateTime current = now == null ? LocalDateTime.now() : now;

        double overdueScore = calculateOverdueScore(source.getNextReviewTime(), source.getLastReviewInterval(), current);
        double weakScore = calculateWeakScore(source.getFailStreak(),
                Boolean.TRUE.equals(source.getActiveWeakPoint()), source.getEaseFactor());
        double difficultyScore = calculateDifficultyScore(source.getDifficultyLevel());
        double sprintScore = calculateSprintScore(source.getDaysToExam());

        double rawTotal = WEIGHT_OVERDUE * overdueScore
                + WEIGHT_WEAK * weakScore
                + WEIGHT_DIFFICULTY * difficultyScore
                + WEIGHT_SPRINT * sprintScore;
        double priorityScore = round2(clamp(rawTotal, 0.0, 100.0));

        PriorityResult result = new PriorityResult();
        result.priorityScore = priorityScore;
        result.overdueScore = round2(overdueScore);
        result.weakScore = round2(weakScore);
        result.difficultyScore = round2(difficultyScore);
        result.sprintScore = round2(sprintScore);
        result.overdueDays = calculateOverdueDays(source.getNextReviewTime(), current);
        result.riskLevel = resolveRiskLevel(priorityScore);
        return result;
    }

    /**
     * S_overdue：遗忘超期风险（0-100）
     */
    public static double calculateOverdueScore(LocalDateTime nextReviewTime, Integer lastReviewInterval,
                                               LocalDateTime now) {
        if (nextReviewTime == null || now == null) {
            return 0.0;
        }
        int interval = lastReviewInterval == null || lastReviewInterval < 1 ? 1 : lastReviewInterval;
        long overdueDays = calculateOverdueDays(nextReviewTime, now);
        if (overdueDays > 0) {
            return Math.min(100.0, OVERDUE_BASE + OVERDUE_EXTRA_MAX * overdueDays / interval);
        }
        // 未超期：按已过间隔比例线性上升（上限 30）
        double minutesUntilDue = Duration.between(now, nextReviewTime).toMinutes();
        double daysUntilDue = minutesUntilDue / 1440.0;
        double elapsedRatio = 1.0 - daysUntilDue / interval;
        return OVERDUE_NOT_DUE_MAX * clamp(elapsedRatio, 0.0, 1.0);
    }

    /**
     * 已超期天数（按完整 24 小时向下取整，未超期返回 0）
     */
    public static long calculateOverdueDays(LocalDateTime nextReviewTime, LocalDateTime now) {
        if (nextReviewTime == null || now == null) {
            return 0L;
        }
        long minutes = Duration.between(nextReviewTime, now).toMinutes();
        if (minutes <= 0L) {
            return 0L;
        }
        return minutes / (60L * 24L);
    }

    /**
     * S_weak：薄弱与连续失败风险（0-100）
     */
    public static double calculateWeakScore(Integer failStreak, boolean activeWeakPoint, Double easeFactor) {
        int streak = failStreak == null || failStreak < 0 ? 0 : failStreak;
        double score = streak * WEAK_FAIL_STEP;
        if (activeWeakPoint) {
            score += WEAK_ACTIVE_BONUS;
        }
        if (easeFactor != null && easeFactor < LOW_EASE_THRESHOLD) {
            score += WEAK_LOW_EASE_BONUS;
        }
        return Math.min(100.0, score);
    }

    /**
     * S_difficulty：卡片难度（0-100）
     */
    public static double calculateDifficultyScore(Integer difficultyLevel) {
        int level = difficultyLevel == null ? DIFFICULTY_MIN : difficultyLevel;
        if (level < DIFFICULTY_MIN) {
            level = DIFFICULTY_MIN;
        }
        if (level > DIFFICULTY_MAX) {
            level = DIFFICULTY_MAX;
        }
        return level * 100.0 / DIFFICULTY_MAX;
    }

    /**
     * S_sprint：冲刺紧迫度（0-100）
     */
    public static double calculateSprintScore(Integer daysToExam) {
        if (daysToExam == null) {
            return SPRINT_FAR;
        }
        if (daysToExam <= SPRINT_DAYS_CRITICAL) {
            return SPRINT_WITHIN_30;
        }
        if (daysToExam <= SPRINT_DAYS_WARNING) {
            return SPRINT_WITHIN_90;
        }
        return SPRINT_FAR;
    }

    /**
     * 风险等级：>=70 HIGH，>=45 MEDIUM，其余 LOW
     */
    public static String resolveRiskLevel(double priorityScore) {
        if (priorityScore >= RISK_HIGH_THRESHOLD) {
            return RISK_HIGH;
        }
        if (priorityScore >= RISK_MEDIUM_THRESHOLD) {
            return RISK_MEDIUM;
        }
        return RISK_LOW;
    }

    private static double clamp(double value, double min, double max) {
        if (value < min) {
            return min;
        }
        if (value > max) {
            return max;
        }
        return value;
    }

    private static double round2(double value) {
        return com.card.learn.common.util.TextFormatUtil.round2(value);
    }
}
