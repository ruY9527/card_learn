package com.card.learn.module.incentive.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.card.learn.module.incentive.model.dto.AchievementCheckDTO;
import com.card.learn.module.incentive.model.dto.GoalSetDTO;
import com.card.learn.module.incentive.model.dto.RankQueryDTO;

import java.util.List;
import com.card.learn.module.incentive.model.vo.AchievementCheckVO;
import com.card.learn.module.incentive.model.vo.AchievementListVO;
import com.card.learn.module.incentive.model.vo.AchievementStatsVO;
import com.card.learn.module.incentive.model.vo.AchievementVO;
import com.card.learn.module.incentive.model.vo.ExpLogVO;
import com.card.learn.module.incentive.model.vo.GoalProgressVO;
import com.card.learn.module.incentive.model.vo.LearningGoalVO;
import com.card.learn.module.incentive.model.vo.RankVO;
import com.card.learn.module.incentive.model.vo.UserLevelVO;

/**
 * 激励系统服务接口（成就、等级、经验值、目标、排行榜）
 */
public interface IIncentiveService {

    // ==================== 经验值 ====================

    /**
     * 发放经验值
     * @param userId 用户ID
     * @param exp 经验值
     * @param sourceType 来源类型
     * @param sourceId 来源ID
     * @param description 描述
     */
    void awardExp(Long userId, int exp, String sourceType, String sourceId, String description);

    /**
     * 幂等发放经验值：同一用户、同一来源、同一来源ID当天只发放一次。
     * 用于学习路径防刷，避免反复提交同一张卡片无限刷经验。
     * @return true=本次实际发放；false=当天已发放过，跳过
     */
    boolean awardExpOnce(Long userId, int exp, String sourceType, String sourceId, String description);

    // ==================== 成就 ====================

    /**
     * 获取成就列表（含用户解锁状态）
     */
    List<AchievementVO> getAchievementList(Long userId, String category);

    /**
     * 获取用户已解锁成就统计
     */
    AchievementListVO getUserAchievements(Long userId);

    /**
     * 获取成就统计概览（管理端）
     */
    AchievementStatsVO getAchievementStats();

    /**
     * 检查并解锁成就
     */
    AchievementCheckVO checkAndUnlockAchievement(AchievementCheckDTO dto);

    // ==================== 等级 ====================

    /**
     * 获取用户等级信息
     */
    UserLevelVO getLevelInfo(Long userId);

    /**
     * 分页查询经验值日志
     */
    Page<ExpLogVO> getExpLogPage(Long userId, String sourceType, int pageNum, int pageSize);

    // ==================== 目标 ====================

    /**
     * 获取当前目标设置
     */
    LearningGoalVO getCurrentGoal(Long userId);

    /**
     * 设置学习目标
     */
    LearningGoalVO setGoal(Long userId, GoalSetDTO dto);

    /**
     * 获取今日目标进度
     */
    GoalProgressVO getGoalProgress(Long userId);

    /**
     * 获取本周目标完成情况
     */
    List<GoalProgressVO> getWeekGoalProgress(Long userId);

    // ==================== 排行榜 ====================

    /**
     * 获取总排行榜
     */
    Page<RankVO> getTotalRank(int pageNum, int pageSize);

    /**
     * 获取周排行榜
     */
    Page<RankVO> getWeekRank(int pageNum, int pageSize);

    /**
     * 获取连击排行榜
     */
    Page<RankVO> getStreakRank(int pageNum, int pageSize);

    /**
     * 获取用户排名
     */
    RankVO getUserRank(Long userId);
}
