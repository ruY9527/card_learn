package com.card.learn.module.learning.algorithm;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.card.learn.common.constant.AppConstants;
import com.card.learn.common.constant.SchedulerAlgorithm;
import com.card.learn.module.learning.mapper.BizUserLearningProfileMapper;
import com.card.learn.module.learning.mapper.BizUserProgressMapper;
import com.card.learn.module.learning.model.entity.BizUserLearningProfile;
import com.card.learn.module.learning.model.entity.BizUserProgress;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 记忆调度统一分流器（v1.9）：根据用户画像在 SM-2 与 FSRS-4.5 间透明切换并落库
 */
@Component
@RequiredArgsConstructor
public class MemorySchedulerDispatcher {

    private final BizUserProgressMapper progressMapper;
    private final BizUserLearningProfileMapper profileMapper;

    public SM2Algorithm.SM2Result scheduleAndSave(Long userId, Long cardId, int status, int quality) {
        BizUserProgress progress = progressMapper.selectByUserIdAndCardId(userId, cardId);
        BizUserLearningProfile profile = profileMapper.selectOne(
                new LambdaQueryWrapper<BizUserLearningProfile>()
                        .eq(BizUserLearningProfile::getUserId, userId));

        SchedulerAlgorithm algorithm = profile == null
                ? SchedulerAlgorithm.SM2
                : SchedulerAlgorithm.fromCode(profile.getSchedulerAlgorithm());
        double desiredRetention = profile == null
                ? FsrsAlgorithm.DEFAULT_RETENTION
                : FsrsAlgorithm.clampRetention(profile.getDesiredRetention());

        double currentEf = (progress != null && progress.getEaseFactor() != null)
                ? progress.getEaseFactor() : AppConstants.SM2_DEFAULT_EASE_FACTOR;
        int currentReps = (progress != null && progress.getRepetitions() != null)
                ? progress.getRepetitions() : AppConstants.SM2_DEFAULT_REPETITIONS;
        int currentInterval = (progress != null && progress.getIntervalDays() != null)
                ? progress.getIntervalDays() : AppConstants.SM2_DEFAULT_INTERVAL;

        // 始终维护 SM-2 字段兼容老客户端与随时回切 SM-2
        SM2Algorithm.SM2Result sm2Result = SM2Algorithm.calculate(quality, currentEf, currentReps, currentInterval);

        LocalDateTime now = LocalDateTime.now();
        int finalInterval = sm2Result.getInterval();
        FsrsAlgorithm.FsrsResult fsrsResult = null;

        if (algorithm == SchedulerAlgorithm.FSRS) {
            if (progress != null) {
                Sm2ToFsrsMigrator.populateIfMissing(progress);
            }
            double elapsedDays = computeElapsedDays(progress, now);
            int grade = FsrsAlgorithm.toGrade(status, quality);
            fsrsResult = FsrsAlgorithm.review(
                    progress == null ? null : progress.getFsrsStability(),
                    progress == null ? null : progress.getFsrsDifficulty(),
                    elapsedDays,
                    grade,
                    desiredRetention);
            finalInterval = fsrsResult.getIntervalDays();
        }

        LocalDateTime nextReviewTime = now.plusDays(finalInterval);
        boolean isNew = (progress == null);
        if (isNew) {
            progress = new BizUserProgress();
            progress.setUserId(userId);
            progress.setCardId(cardId);
        }
        progress.setStatus(status);
        progress.setNextReviewTime(nextReviewTime);
        progress.setEaseFactor(sm2Result.getEaseFactor());
        progress.setRepetitions(sm2Result.getRepetitions());
        progress.setIntervalDays(finalInterval);
        progress.setLastReviewTime(now);
        if (fsrsResult != null) {
            progress.setFsrsStability(fsrsResult.getStability());
            progress.setFsrsDifficulty(fsrsResult.getDifficulty());
            progress.setFsrsState(fsrsResult.getNextState());
        }
        SmartReviewProgressUtil.apply(progress, quality, finalInterval, LocalDate.now());

        if (isNew) {
            progressMapper.insert(progress);
        } else {
            progressMapper.updateById(progress);
        }
        return new SM2Algorithm.SM2Result(finalInterval, sm2Result.getEaseFactor(), sm2Result.getRepetitions());
    }

    public static double computeElapsedDays(BizUserProgress progress, LocalDateTime now) {
        if (progress == null) {
            return 0.0;
        }
        LocalDateTime last = progress.getLastReviewTime() != null
                ? progress.getLastReviewTime() : progress.getUpdateTime();
        if (last == null || last.isAfter(now)) {
            return 0.0;
        }
        long minutes = Duration.between(last, now).toMinutes();
        return Math.max(0.0, minutes / 1440.0);
    }
}
