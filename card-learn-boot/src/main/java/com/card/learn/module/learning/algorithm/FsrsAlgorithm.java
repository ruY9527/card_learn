package com.card.learn.module.learning.algorithm;

import lombok.Data;

/**
 * FSRS-4.5 下一代间隔重复记忆算法引擎（v1.9，纯数学无 Spring 依赖）
 * <p>三要素记忆模型：Difficulty D ∈ [1, 10]、Stability S > 0（天）、Retrievability R ∈ [0, 1]。
 * 评分档位 G ∈ {1=Again(不熟), 2=Hard(模糊), 3=Good(掌握), 4=Easy(秒懂)}。</p>
 */
public final class FsrsAlgorithm {

    public static final double DEFAULT_RETENTION = 0.90;
    public static final double MIN_RETENTION = 0.80;
    public static final double MAX_RETENTION = 0.95;
    public static final double MIN_DIFFICULTY = 1.0;
    public static final double MAX_DIFFICULTY = 10.0;
    public static final double MIN_STABILITY = 0.1;
    public static final int MAX_INTERVAL_DAYS = 365;

    /** FSRS-4.5 开源标准 17 维默认权重 */
    private static final double[] W = new double[] {
        0.4872, 1.4003, 3.7145, 13.8206,
        5.1618, 1.2298, 0.8975, 0.031,
        1.6474, 0.1367, 1.0461, 2.1072,
        0.0793, 0.3246, 1.587, 0.2272, 2.8755
    };

    private static final double FACTOR = 19.0 / 81.0;
    private static final double DECAY = -0.5;

    private FsrsAlgorithm() {
    }

    @Data
    public static class FsrsResult {
        private final double stability;
        private final double difficulty;
        private final double retrievability;
        private final int intervalDays;
        private final String nextState;

        public FsrsResult(double stability, double difficulty, double retrievability,
                          int intervalDays, String nextState) {
            this.stability = stability;
            this.difficulty = difficulty;
            this.retrievability = retrievability;
            this.intervalDays = intervalDays;
            this.nextState = nextState;
        }
    }

    /**
     * 钳位目标记忆保留率至 [0.80, 0.95]
     */
    public static double clampRetention(Double desiredRetention) {
        if (desiredRetention == null || Double.isNaN(desiredRetention)) {
            return DEFAULT_RETENTION;
        }
        return Math.max(MIN_RETENTION, Math.min(MAX_RETENTION, desiredRetention));
    }

    /**
     * 计算给定经过天数 elapsedDays 与稳定性 S 下的实时可提取性 R(t, S) ∈ [0, 1]
     */
    public static double retrievability(double elapsedDays, double stability) {
        double safeElapsed = Math.max(0.0, elapsedDays);
        double safeS = Math.max(MIN_STABILITY, stability);
        return Math.pow(1.0 + FACTOR * safeElapsed / safeS, DECAY);
    }

    /**
     * 计算使记忆保留率恰好降到 desiredRetention 时的下次最优间隔天数
     */
    public static int nextInterval(double stability, double desiredRetention) {
        double r = clampRetention(desiredRetention);
        double raw = (Math.max(MIN_STABILITY, stability) / FACTOR) * (Math.pow(r, 1.0 / DECAY) - 1.0);
        int days = (int) Math.round(raw);
        return Math.max(1, Math.min(MAX_INTERVAL_DAYS, days));
    }

    /**
     * 将系统既有 status (0不熟/1模糊/2掌握) 或 SM-2 quality (0-5) 映射为 FSRS 评分 G (1-4)
     */
    public static int toGrade(Integer status, Integer quality) {
        if (quality != null) {
            if (quality <= 1) return 1;
            if (quality <= 3) return 2;
            if (quality == 4) return 3;
            return 4;
        }
        if (status == null || status <= 0) return 1;
        if (status == 1) return 2;
        return 3;
    }

    /**
     * 计算本次复习后的新 FSRS 状态
     *
     * @param currentStability  当前稳定性（首次学习传 null 或 <=0）
     * @param currentDifficulty 当前难度（首次学习传 null 或 <=0）
     * @param elapsedDays       距上次复习经过天数
     * @param grade             本次评分 1=Again, 2=Hard, 3=Good, 4=Easy
     * @param desiredRetention  目标记忆保留率 (0.80-0.95)
     */
    public static FsrsResult review(Double currentStability,
                                    Double currentDifficulty,
                                    double elapsedDays,
                                    int grade,
                                    double desiredRetention) {
        int g = Math.max(1, Math.min(4, grade));
        double targetR = clampRetention(desiredRetention);

        // 首次学习初始化
        if (currentStability == null || currentStability <= 0.0
                || currentDifficulty == null || currentDifficulty <= 0.0) {
            double initS = Math.max(MIN_STABILITY, W[g - 1]);
            double initD = initDifficulty(g);
            int interval = (g == 1) ? 1 : nextInterval(initS, targetR);
            String state = (g == 1) ? "LEARNING" : "REVIEW";
            return new FsrsResult(round2(initS), round2(initD), 1.0, interval, state);
        }

        double s = Math.max(MIN_STABILITY, currentStability);
        double d = clampDifficulty(currentDifficulty);
        double r = retrievability(elapsedDays, s);

        // 难度更新（带均值回归，防止 Ease Hell）
        double d0Good = initDifficulty(3);
        double nextD = clampDifficulty(W[7] * d0Good + (1.0 - W[7]) * (d - W[6] * (g - 3)));

        double nextS;
        String nextState;
        int interval;
        if (g == 1) {
            // 遗忘重来：稳定性衰减且不超过原稳定性
            double decayed = W[11]
                    * Math.pow(nextD, -W[12])
                    * (Math.pow(s + 1.0, W[13]) - 1.0)
                    * Math.exp(W[14] * (1.0 - r));
            nextS = Math.max(MIN_STABILITY, Math.min(s, decayed));
            nextState = "RELEARNING";
            interval = 1;
        } else {
            double hardPenalty = (g == 2) ? W[15] : 1.0;
            double easyBonus = (g == 4) ? W[16] : 1.0;
            double growth = Math.exp(W[8])
                    * (11.0 - nextD)
                    * Math.pow(s, -W[9])
                    * (Math.exp(W[10] * (1.0 - r)) - 1.0)
                    * hardPenalty
                    * easyBonus;
            nextS = Math.max(MIN_STABILITY, s * (growth + 1.0));
            nextState = "REVIEW";
            interval = nextInterval(nextS, targetR);
        }
        return new FsrsResult(round2(nextS), round2(nextD), round4(r), interval, nextState);
    }

    private static double initDifficulty(int grade) {
        return clampDifficulty(W[4] - (grade - 3) * W[5]);
    }

    private static double clampDifficulty(double d) {
        return Math.max(MIN_DIFFICULTY, Math.min(MAX_DIFFICULTY, d));
    }

    private static double round2(double v) {
        return com.card.learn.common.util.TextFormatUtil.round2(v);
    }

    private static double round4(double v) {
        return com.card.learn.common.util.TextFormatUtil.round4(v);
    }
}
