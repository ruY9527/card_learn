package com.card.learn.module.incentive.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.card.learn.common.constant.AppConstants;
import com.card.learn.common.exception.BusinessException;
import com.card.learn.common.constant.AppMessages;
import com.card.learn.module.incentive.model.dto.AchievementCheckDTO;
import com.card.learn.module.community.model.entity.BizCardComment;
import com.card.learn.module.content.model.entity.BizCardDraft;
import com.card.learn.module.incentive.model.entity.BizUserAchievement;
import com.card.learn.module.incentive.model.entity.BizUserLevel;
import com.card.learn.module.incentive.mapper.BizAchievementMapper;
import com.card.learn.module.incentive.mapper.BizUserAchievementMapper;
import com.card.learn.module.incentive.service.AchievementService;
import com.card.learn.module.incentive.service.DailyCountService;
import com.card.learn.module.incentive.service.ExpLevelService;
import com.card.learn.module.community.service.IBizCardCommentService;
import com.card.learn.module.content.service.IBizCardDraftService;
import com.card.learn.module.incentive.model.vo.AchievementCheckVO;
import com.card.learn.module.incentive.model.vo.AchievementListVO;
import com.card.learn.module.incentive.model.vo.AchievementStatsVO;
import com.card.learn.module.incentive.model.vo.AchievementVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * 成就Service实现
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AchievementServiceImpl implements AchievementService {

    /** 投稿审批通过状态 */
    private static final String AUDIT_APPROVED = AppConstants.AUDIT_APPROVED;

    /** 无经验奖励 */
    private static final int NO_EXP_REWARD = 0;

    private final BizAchievementMapper achievementMapper;

    private final BizUserAchievementMapper userAchievementMapper;

    private final ExpLevelService expLevelService;

    private final DailyCountService dailyCountService;

    private final IBizCardCommentService cardCommentService;

    private final IBizCardDraftService cardDraftService;

    @Override
    public List<AchievementVO> getAchievementList(Long userId, String category) {
        return achievementMapper.selectAchievementList(userId, category);
    }

    @Override
    public AchievementListVO getUserAchievements(Long userId) {
        AchievementListVO vo = new AchievementListVO();
        List<AchievementVO> all = achievementMapper.selectAchievementList(userId, null);
        if (all == null) {
            all = new ArrayList<>();
        }
        int unlockedCount = 0;
        for (AchievementVO achievement : all) {
            if (Boolean.TRUE.equals(achievement.getUnlocked())) {
                unlockedCount++;
            }
        }
        vo.setTotalCount(all.size());
        vo.setUnlockedCount(unlockedCount);
        vo.setAchievements(all);
        return vo;
    }

    @Override
    public AchievementStatsVO getAchievementStats() {
        return new AchievementStatsVO(achievementMapper.selectCount(null));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public AchievementCheckVO checkAndUnlockAchievement(AchievementCheckDTO dto) {
        Long userId = dto.getUserId();
        String actionType = dto.getActionType();

        AchievementCheckVO result = new AchievementCheckVO();
        result.setNewAchievements(new ArrayList<>());
        result.setLeveledUp(false);

        // 记录解锁前等级，用于判断是否因成就奖励经验而升级
        BizUserLevel levelBefore = expLevelService.getOrCreateUserLevel(userId);
        int oldLevel = levelBefore.getLevel() != null ? levelBefore.getLevel() : 1;

        // 获取用户统计数据（历史累计，非仅当天）
        int learnCount = dailyCountService.getDailyCountSum(userId, AppConstants.COUNT_TYPE_LEARN);
        int masterCount = dailyCountService.getDailyCountSum(userId, AppConstants.COUNT_TYPE_MASTER);
        int reviewCount = dailyCountService.getDailyCountSum(userId, AppConstants.COUNT_TYPE_REVIEW);
        int streakDays = dailyCountService.getStreakDays(userId);

        List<AchievementVO> allAchievements = achievementMapper.selectAchievementList(userId, null);
        if (allAchievements == null) {
            allAchievements = new ArrayList<>();
        }

        for (AchievementVO achievement : allAchievements) {
            if (Boolean.TRUE.equals(achievement.getUnlocked())) {
                continue;
            }
            if (!shouldUnlock(achievement, userId, actionType, learnCount, masterCount, reviewCount, streakDays)) {
                continue;
            }
            unlockAchievement(userId, achievement);
            result.getNewAchievements().add(achievement);

            int expReward = achievement.getExpReward() != null ? achievement.getExpReward() : NO_EXP_REWARD;
            if (expReward > NO_EXP_REWARD) {
                expLevelService.awardExp(userId, expReward, AppConstants.EXP_SOURCE_ACHIEVEMENT,
                        String.valueOf(achievement.getAchievementId()),
                        "解锁成就: " + achievement.getName());
            }
        }

        BizUserLevel userLevel = expLevelService.getOrCreateUserLevel(userId);
        int level = userLevel.getLevel() != null ? userLevel.getLevel() : 1;
        result.setTotalExp(userLevel.getTotalExp());
        result.setLevel(level);
        result.setLeveledUp(level > oldLevel);
        return result;
    }

    private boolean shouldUnlock(AchievementVO achievement, Long userId, String actionType,
                                 int learnCount, int masterCount, int reviewCount, int streakDays) {
        String category = achievement.getCategory();
        if (AppConstants.ACHIEVEMENT_CATEGORY_COUNT.equals(category)) {
            return checkCountAchievement(achievement, learnCount, masterCount, reviewCount);
        }
        if (AppConstants.ACHIEVEMENT_CATEGORY_STREAK.equals(category)) {
            return checkStreakAchievement(achievement, streakDays);
        }
        if (AppConstants.ACHIEVEMENT_CATEGORY_SOCIAL.equals(category)) {
            return checkSocialAchievement(achievement, userId, actionType);
        }
        // 科目成就需要额外数据，暂跳过
        return false;
    }

    private boolean checkCountAchievement(AchievementVO achievement, int learnCount,
                                          int masterCount, int reviewCount) {
        String code = achievement.getCode();
        switch (code) {
            case AppConstants.ACHIEVE_FIRST_LEARN:
                return learnCount >= 1;
            case AppConstants.ACHIEVE_FIRST_MASTER:
                return masterCount >= 1;
            case AppConstants.ACHIEVE_FIRST_REVIEW:
                return reviewCount >= 1;
            case AppConstants.ACHIEVE_LEARN_50:
                return learnCount >= 50;
            case AppConstants.ACHIEVE_LEARN_100:
                return learnCount >= 100;
            case AppConstants.ACHIEVE_LEARN_300:
                return learnCount >= 300;
            case AppConstants.ACHIEVE_LEARN_500:
                return learnCount >= 500;
            case AppConstants.ACHIEVE_LEARN_1000:
                return learnCount >= 1000;
            case AppConstants.ACHIEVE_MASTER_10:
                return masterCount >= 10;
            case AppConstants.ACHIEVE_MASTER_50:
                return masterCount >= 50;
            case AppConstants.ACHIEVE_MASTER_100:
                return masterCount >= 100;
            case AppConstants.ACHIEVE_MASTER_300:
                return masterCount >= 300;
            case AppConstants.ACHIEVE_MASTER_500:
                return masterCount >= 500;
            default:
                return false;
        }
    }

    private boolean checkStreakAchievement(AchievementVO achievement, int streakDays) {
        int conditionValue = achievement.getConditionValue() != null ? achievement.getConditionValue() : 0;
        if (streakDays < conditionValue) {
            return false;
        }
        return Arrays.asList(AppConstants.ACHIEVE_STREAK_3, AppConstants.ACHIEVE_STREAK_7,
                        AppConstants.ACHIEVE_STREAK_14, AppConstants.ACHIEVE_STREAK_30,
                        AppConstants.ACHIEVE_STREAK_60, AppConstants.ACHIEVE_STREAK_100)
                .contains(achievement.getCode());
    }

    private boolean checkSocialAchievement(AchievementVO achievement, Long userId, String actionType) {
        // 必须校验真实数据，不能仅凭客户端传入的 actionType 发成就（否则可被随意触发）
        if (AppConstants.ACHIEVE_FIRST_COMMENT.equals(achievement.getCode())) {
            long count = cardCommentService.count(
                    new LambdaQueryWrapper<BizCardComment>().eq(BizCardComment::getUserId, userId));
            return count > 0;
        }
        if (AppConstants.ACHIEVE_FIRST_CONTRIBUTE.equals(achievement.getCode())) {
            // 投稿已通过审批才算真实贡献
            long count = cardDraftService.count(
                    new LambdaQueryWrapper<BizCardDraft>()
                            .eq(BizCardDraft::getCreateBy, userId)
                            .eq(BizCardDraft::getAuditStatus, AUDIT_APPROVED));
            return count > 0;
        }
        return false;
    }

    private void unlockAchievement(Long userId, AchievementVO achievement) {
        LocalDateTime now = LocalDateTime.now();
        BizUserAchievement ua = new BizUserAchievement();
        ua.setUserId(userId);
        ua.setAchievementId(achievement.getAchievementId());
        ua.setAchievementCode(achievement.getCode());
        ua.setAchievedAt(now);
        userAchievementMapper.insert(ua);
        achievement.setUnlocked(true);
        achievement.setAchievedAt(now);
        log.info("用户 {} 解锁成就: {}", userId, achievement.getName());
    }
}
