package com.card.learn.common.util;

/**
 * 等级经验值计算工具
 * <p>
 * 纯函数集合，不依赖任何 Spring 容器与数据库，便于单测与跨层复用。
 * </p>
 */
public final class LevelExpUtil {

    /** 等级经验值配置：1-indexed，索引=等级，值=升到该等级所需累计经验；索引0为占位 */
    private static final int[] LEVEL_EXP = {0, 0, 100, 300, 600, 1000, 1500, 2100, 2800, 3600, 4500};

    /** 百分比精度：保留 1 位小数 */
    private static final double PERCENT_SCALE = 10.0;

    /** 百分比上限 */
    private static final double PERCENT_MAX = 100.0;

    /** 百分比下限 */
    private static final double PERCENT_MIN = 0.0;

    private LevelExpUtil() {
    }

    /**
     * 等级经验值配置表（只读视图）
     */
    public static int[] levelExp() {
        return LEVEL_EXP.clone();
    }

    /**
     * 最高等级
     */
    public static int maxLevel() {
        return LEVEL_EXP.length - 1;
    }

    /**
     * 指定等级的累计经验门槛
     */
    public static int expOfLevel(int level) {
        if (level < 0) {
            return LEVEL_EXP[0];
        }
        if (level >= LEVEL_EXP.length) {
            return LEVEL_EXP[LEVEL_EXP.length - 1];
        }
        return LEVEL_EXP[level];
    }

    /**
     * 根据累计经验计算等级（纯函数，便于单测）
     */
    public static int calculateLevel(int totalExp) {
        for (int i = LEVEL_EXP.length - 1; i >= 1; i--) {
            if (totalExp >= LEVEL_EXP[i]) {
                return i;
            }
        }
        return 1;
    }

    /**
     * 等级进度百分比纯计算（1-indexed；新用户 level=1、totalExp=0 应为 0%，而非 -50%）
     */
    public static double calculateLevelProgressPercent(int level, int totalExp) {
        if (level < 1 || level >= LEVEL_EXP.length) {
            return PERCENT_MAX;
        }
        int nextLevel = level + 1;
        if (nextLevel > LEVEL_EXP.length - 1) {
            return PERCENT_MAX;
        }
        int currentLevelExp = LEVEL_EXP[level];
        int nextLevelExp = LEVEL_EXP[nextLevel];
        int rangeExp = nextLevelExp - currentLevelExp;
        int progressExp = totalExp - currentLevelExp;
        double percent = rangeExp > 0
                ? Math.round(progressExp * 100.0 / rangeExp * PERCENT_SCALE) / PERCENT_SCALE
                : PERCENT_MAX;
        // 钳位到 [0,100]，避免数据异常时出现 -50.0% 或超过 100%
        return Math.max(PERCENT_MIN, Math.min(PERCENT_MAX, percent));
    }
}
