package com.card.learn.module.incentive.service;

import com.card.learn.module.incentive.model.dto.AchievementCheckDTO;
import com.card.learn.module.incentive.model.vo.AchievementCheckVO;
import com.card.learn.module.incentive.model.vo.AchievementListVO;
import com.card.learn.module.incentive.model.vo.AchievementStatsVO;
import com.card.learn.module.incentive.model.vo.AchievementVO;

import java.util.List;

/**
 * 成就Service
 */
public interface AchievementService {

    /**
     * 查询成就列表
     */
    List<AchievementVO> getAchievementList(Long userId, String category);

    /**
     * 查询用户成就汇总
     */
    AchievementListVO getUserAchievements(Long userId);

    /**
     * 查询成就统计
     */
    AchievementStatsVO getAchievementStats();

    /**
     * 检查并解锁成就
     */
    AchievementCheckVO checkAndUnlockAchievement(AchievementCheckDTO dto);
}
