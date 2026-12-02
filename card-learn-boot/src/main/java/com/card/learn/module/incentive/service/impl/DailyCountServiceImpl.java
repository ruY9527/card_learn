package com.card.learn.module.incentive.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.card.learn.common.constant.AppConstants;
import com.card.learn.module.incentive.model.entity.BizLearningStreak;
import com.card.learn.module.incentive.model.entity.BizUserDailyCount;
import com.card.learn.module.incentive.mapper.BizLearningStreakMapper;
import com.card.learn.module.incentive.mapper.BizUserDailyCountMapper;
import com.card.learn.module.incentive.service.DailyCountService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDate;

/**
 * 每日学习计数与连续天数Service实现
 */
@Service
@RequiredArgsConstructor
public class DailyCountServiceImpl implements DailyCountService {

    /** 今日计数初始值 */
    private static final int INITIAL_COUNT = 0;

    private final BizUserDailyCountMapper dailyCountMapper;

    private final BizLearningStreakMapper streakMapper;

    @Override
    public void updateDailyCount(Long userId, String sourceType) {
        LocalDate today = LocalDate.now();
        BizUserDailyCount count = dailyCountMapper.selectByUserAndDate(userId, today);
        if (count == null) {
            count = new BizUserDailyCount();
            count.setUserId(userId);
            count.setCountDate(today);
            count.setLearnCount(INITIAL_COUNT);
            count.setMasterCount(INITIAL_COUNT);
            count.setReviewCount(INITIAL_COUNT);
            dailyCountMapper.insert(count);
        }

        if (AppConstants.EXP_SOURCE_STUDY.equals(sourceType)) {
            count.setLearnCount(increment(count.getLearnCount()));
        } else if (AppConstants.EXP_SOURCE_MASTER.equals(sourceType)) {
            count.setMasterCount(increment(count.getMasterCount()));
        } else if (AppConstants.EXP_SOURCE_REVIEW.equals(sourceType)) {
            count.setReviewCount(increment(count.getReviewCount()));
        }
        dailyCountMapper.updateById(count);
    }

    @Override
    public int getDailyCountSum(Long userId, String type) {
        // 历史累计（跨所有日期），累计型成就依赖此值；仅查当天会导致累计成就永不解锁
        Integer sum = dailyCountMapper.sumByUserAndType(userId, type);
        return sum != null ? sum : INITIAL_COUNT;
    }

    @Override
    public int getStreakDays(Long userId) {
        LambdaQueryWrapper<BizLearningStreak> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(BizLearningStreak::getUserId, userId);
        BizLearningStreak streak = streakMapper.selectOne(wrapper);
        if (streak == null || streak.getCurrentStreak() == null) {
            return INITIAL_COUNT;
        }
        return streak.getCurrentStreak();
    }

    private int increment(Integer current) {
        return (current != null ? current : INITIAL_COUNT) + 1;
    }
}
