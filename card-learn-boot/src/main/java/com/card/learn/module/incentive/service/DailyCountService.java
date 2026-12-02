package com.card.learn.module.incentive.service;

/**
 * 每日学习计数与连续天数Service
 */
public interface DailyCountService {

    /**
     * 按经验来源类型累加当日计数
     */
    void updateDailyCount(Long userId, String sourceType);

    /**
     * 查询用户历史累计次数（跨所有日期）
     */
    int getDailyCountSum(Long userId, String type);

    /**
     * 查询用户当前连续学习天数
     */
    int getStreakDays(Long userId);
}
