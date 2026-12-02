package com.card.learn.module.incentive.service;

import com.card.learn.module.incentive.model.dto.GoalSetDTO;
import com.card.learn.module.incentive.model.vo.GoalProgressVO;
import com.card.learn.module.incentive.model.vo.LearningGoalVO;

import java.util.List;

/**
 * 学习目标Service
 */
public interface LearningGoalService {

    /**
     * 查询当前学习目标
     */
    LearningGoalVO getCurrentGoal(Long userId);

    /**
     * 设置学习目标
     */
    LearningGoalVO setGoal(Long userId, GoalSetDTO dto);

    /**
     * 查询今日目标进度
     */
    GoalProgressVO getGoalProgress(Long userId);

    /**
     * 查询本周目标进度
     */
    List<GoalProgressVO> getWeekGoalProgress(Long userId);

    /**
     * 经验发放后推进目标进度
     */
    void updateGoalProgress(Long userId, String sourceType);
}
