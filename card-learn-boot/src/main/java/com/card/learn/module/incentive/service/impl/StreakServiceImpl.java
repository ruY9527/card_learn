package com.card.learn.module.incentive.service.impl;

import com.card.learn.module.incentive.mapper.BizLearningStreakMapper;
import com.card.learn.module.incentive.model.dto.StreakInfoDTO;
import com.card.learn.module.incentive.model.entity.BizLearningStreak;
import com.card.learn.module.incentive.service.StreakService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDate;

/**
 * 连续学习记录服务实现
 */
@Service
@RequiredArgsConstructor
public class StreakServiceImpl implements StreakService {

    private final BizLearningStreakMapper streakMapper;

    @Override
    public StreakInfoDTO getStreak(Long userId) {
        BizLearningStreak streak = streakMapper.selectByUserId(userId);
        if (streak == null) {
            return null;
        }
        StreakInfoDTO dto = new StreakInfoDTO();
        dto.setCurrentStreak(streak.getCurrentStreak());
        dto.setLongestStreak(streak.getLongestStreak());
        dto.setLastStudyDate(streak.getLastStudyDate());
        dto.setTotalDays(streak.getTotalDays());
        return dto;
    }

    @Override
    public void recordStudy(Long userId) {
        LocalDate today = LocalDate.now();
        BizLearningStreak streak = streakMapper.selectByUserId(userId);

        if (streak == null) {
            streak = new BizLearningStreak();
            streak.setUserId(userId);
            streak.setCurrentStreak(1);
            streak.setLongestStreak(1);
            streak.setLastStudyDate(today);
            streak.setTotalDays(1);
            streakMapper.insert(streak);
            return;
        }

        LocalDate lastStudyDate = streak.getLastStudyDate();
        if (lastStudyDate == null) {
            streak.setCurrentStreak(1);
            streak.setTotalDays(valueOrZero(streak.getTotalDays()) + 1);
        } else if (lastStudyDate.equals(today)) {
            // 今天已记录，不重复累加
            return;
        } else if (lastStudyDate.equals(today.minusDays(1))) {
            streak.setCurrentStreak(valueOrZero(streak.getCurrentStreak()) + 1);
            streak.setTotalDays(valueOrZero(streak.getTotalDays()) + 1);
        } else {
            streak.setCurrentStreak(1);
            streak.setTotalDays(valueOrZero(streak.getTotalDays()) + 1);
        }

        if (valueOrZero(streak.getCurrentStreak()) > valueOrZero(streak.getLongestStreak())) {
            streak.setLongestStreak(streak.getCurrentStreak());
        }
        streak.setLastStudyDate(today);
        streakMapper.updateById(streak);
    }

    private int valueOrZero(Integer value) {
        return value != null ? value : 0;
    }
}
