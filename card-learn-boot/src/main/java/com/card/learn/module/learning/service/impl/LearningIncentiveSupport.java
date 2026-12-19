package com.card.learn.module.learning.service.impl;

import com.card.learn.common.constant.AppConstants;
import com.card.learn.common.constant.AppMessages;
import com.card.learn.module.incentive.model.dto.AchievementCheckDTO;
import com.card.learn.module.incentive.service.IIncentiveService;
import com.card.learn.module.incentive.service.StreakService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/**
 * 学习激励与连续记录支撑组件
 * <p>
 * 从 {@link LearningServiceImpl} 抽离的横切副作用：连续学习天数维护与经验/成就发放，
 * 供 SM-2 复习提交与简化学复习两条路径共用。
 * </p>
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class LearningIncentiveSupport {

    /** 状态：掌握 */
    private static final int STATUS_MASTERED = com.card.learn.common.constant.StudyStatus.MASTERED.getCode();

    private final IIncentiveService incentiveService;

    private final StreakService streakService;

    /**
     * 幂等发放学习/掌握经验并检查成就，防止重复提交刷经验。
     *
     * @param userId 用户ID
     * @param cardId 卡片ID
     * @param status 学习状态
     */
    public void applyIncentives(Long userId, Long cardId, Integer status) {
        if (userId == null || cardId == null) {
            return;
        }
        String cardIdStr = String.valueOf(cardId);
        incentiveService.awardExpOnce(userId, AppConstants.EXP_REWARD_STUDY,
                AppConstants.EXP_SOURCE_STUDY, cardIdStr, AppMessages.STUDY_CARD);
        if (status != null && status == STATUS_MASTERED) {
            incentiveService.awardExpOnce(userId, AppConstants.EXP_REWARD_MASTER,
                    AppConstants.EXP_SOURCE_MASTER, cardIdStr, AppMessages.MASTER_CARD);
        }

        AchievementCheckDTO learnCheck = new AchievementCheckDTO();
        learnCheck.setUserId(userId);
        learnCheck.setActionType(AppConstants.ACTION_TYPE_LEARN);
        learnCheck.setSourceId(cardIdStr);
        incentiveService.checkAndUnlockAchievement(learnCheck);

        if (status != null && status == STATUS_MASTERED) {
            AchievementCheckDTO masterCheck = new AchievementCheckDTO();
            masterCheck.setUserId(userId);
            masterCheck.setActionType(AppConstants.ACTION_TYPE_MASTER);
            masterCheck.setSourceId(cardIdStr);
            incentiveService.checkAndUnlockAchievement(masterCheck);
        }
    }

    /**
     * 维护连续学习记录：首次创建、同日幂等、连续递增、断签重置。
     *
     * @param userId 用户ID
     */
    public void updateLearningStreak(Long userId) {
        streakService.recordStudy(userId);
    }
}
