package com.card.learn.module.incentive.service.impl;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.card.learn.common.util.LevelExpUtil;
import com.card.learn.module.incentive.model.dto.AchievementCheckDTO;
import com.card.learn.module.incentive.model.dto.GoalSetDTO;
import com.card.learn.module.incentive.service.AchievementService;
import com.card.learn.module.incentive.service.ExpLevelService;
import com.card.learn.module.incentive.service.IIncentiveService;
import com.card.learn.module.incentive.service.LearningGoalService;
import com.card.learn.module.incentive.service.RankingService;
import com.card.learn.module.incentive.model.vo.AchievementCheckVO;
import com.card.learn.module.incentive.model.vo.AchievementListVO;
import com.card.learn.module.incentive.model.vo.AchievementStatsVO;
import com.card.learn.module.incentive.model.vo.AchievementVO;
import com.card.learn.module.incentive.model.vo.ExpLogVO;
import com.card.learn.module.incentive.model.vo.GoalProgressVO;
import com.card.learn.module.incentive.model.vo.LearningGoalVO;
import com.card.learn.module.incentive.model.vo.RankVO;
import com.card.learn.module.incentive.model.vo.UserLevelVO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * 激励系统门面
 * <p>
 * 对外保持原有 {@link IIncentiveService} 契约，内部按职责委派到经验值、成就、目标、计数、排行榜五个子服务。
 * </p>
 */
@Service
@RequiredArgsConstructor
public class IncentiveServiceImpl implements IIncentiveService {

    private final ExpLevelService expLevelService;

    private final AchievementService achievementService;

    private final LearningGoalService learningGoalService;

    private final RankingService rankingService;

    // ==================== 经验值 ====================

    @Override
    public void awardExp(Long userId, int exp, String sourceType, String sourceId, String description) {
        expLevelService.awardExp(userId, exp, sourceType, sourceId, description);
    }

    @Override
    public boolean awardExpOnce(Long userId, int exp, String sourceType, String sourceId, String description) {
        return expLevelService.awardExpOnce(userId, exp, sourceType, sourceId, description);
    }

    @Override
    public UserLevelVO getLevelInfo(Long userId) {
        return expLevelService.getLevelInfo(userId);
    }

    @Override
    public Page<ExpLogVO> getExpLogPage(Long userId, String sourceType, int pageNum, int pageSize) {
        return expLevelService.getExpLogPage(userId, sourceType, pageNum, pageSize);
    }

    // ==================== 成就 ====================

    @Override
    public List<AchievementVO> getAchievementList(Long userId, String category) {
        return achievementService.getAchievementList(userId, category);
    }

    @Override
    public AchievementListVO getUserAchievements(Long userId) {
        return achievementService.getUserAchievements(userId);
    }

    @Override
    public AchievementStatsVO getAchievementStats() {
        return achievementService.getAchievementStats();
    }

    @Override
    public AchievementCheckVO checkAndUnlockAchievement(AchievementCheckDTO dto) {
        return achievementService.checkAndUnlockAchievement(dto);
    }

    // ==================== 目标 ====================

    @Override
    public LearningGoalVO getCurrentGoal(Long userId) {
        return learningGoalService.getCurrentGoal(userId);
    }

    @Override
    public LearningGoalVO setGoal(Long userId, GoalSetDTO dto) {
        return learningGoalService.setGoal(userId, dto);
    }

    @Override
    public GoalProgressVO getGoalProgress(Long userId) {
        return learningGoalService.getGoalProgress(userId);
    }

    @Override
    public List<GoalProgressVO> getWeekGoalProgress(Long userId) {
        return learningGoalService.getWeekGoalProgress(userId);
    }

    // ==================== 排行榜 ====================

    @Override
    public Page<RankVO> getTotalRank(int pageNum, int pageSize) {
        return rankingService.getTotalRank(pageNum, pageSize);
    }

    @Override
    public Page<RankVO> getWeekRank(int pageNum, int pageSize) {
        return rankingService.getWeekRank(pageNum, pageSize);
    }

    @Override
    public Page<RankVO> getStreakRank(int pageNum, int pageSize) {
        return rankingService.getStreakRank(pageNum, pageSize);
    }

    @Override
    public RankVO getUserRank(Long userId) {
        return rankingService.getUserRank(userId);
    }

    // ==================== 兼容入口 ====================

    /**
     * 根据累计经验计算等级。
     *
     * @deprecated 迁移至 {@link LevelExpUtil#calculateLevel(int)}，保留以维持既有调用方兼容。
     */
    @Deprecated
    public static int calculateLevel(int totalExp) {
        return LevelExpUtil.calculateLevel(totalExp);
    }

    /**
     * 等级进度百分比。
     *
     * @deprecated 迁移至 {@link LevelExpUtil#calculateLevelProgressPercent(int, int)}，保留以维持既有调用方兼容。
     */
    @Deprecated
    public static double calculateLevelProgressPercent(int level, int totalExp) {
        return LevelExpUtil.calculateLevelProgressPercent(level, totalExp);
    }
}
