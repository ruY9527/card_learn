package com.card.learn.module.learning.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.card.learn.common.constant.SchedulerAlgorithm;
import com.card.learn.common.exception.BusinessException;
import com.card.learn.module.learning.algorithm.FsrsAlgorithm;
import com.card.learn.module.learning.algorithm.FsrsCalibrator;
import com.card.learn.module.learning.algorithm.MemorySchedulerDispatcher;
import com.card.learn.module.learning.algorithm.Sm2ToFsrsMigrator;
import com.card.learn.module.learning.mapper.BizStudyHistoryMapper;
import com.card.learn.module.learning.mapper.BizUserLearningProfileMapper;
import com.card.learn.module.learning.mapper.BizUserProgressMapper;
import com.card.learn.module.learning.model.dto.FsrsSettingsDTO;
import com.card.learn.module.learning.model.entity.BizStudyHistory;
import com.card.learn.module.learning.model.entity.BizUserLearningProfile;
import com.card.learn.module.learning.model.entity.BizUserProgress;
import com.card.learn.module.learning.model.vo.FsrsCalibrateResultVO;
import com.card.learn.module.learning.model.vo.FsrsCardPreviewVO;
import com.card.learn.module.learning.model.vo.FsrsForecastVO;
import com.card.learn.module.learning.model.vo.FsrsMigrateResultVO;
import com.card.learn.module.learning.model.vo.FsrsSettingsVO;
import com.card.learn.module.learning.service.IFsrsService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * FSRS-4.5 记忆状态预览、负荷模拟与配置服务实现（v1.9 Phase 2）
 */
@Service
@RequiredArgsConstructor
public class FsrsServiceImpl implements IFsrsService {

    private static final String[] GRADE_LABELS = new String[] { "不熟", "模糊", "掌握", "秒懂" };

    private final BizUserProgressMapper progressMapper;
    private final BizUserLearningProfileMapper profileMapper;
    private final BizStudyHistoryMapper studyHistoryMapper;

    @Override
    public FsrsCardPreviewVO previewCard(Long userId, Long cardId) {
        requireUser(userId);
        BizUserLearningProfile profile = getOrCreateProfile(userId);
        double retention = FsrsAlgorithm.clampRetention(profile.getDesiredRetention());
        BizUserProgress progress = progressMapper.selectByUserIdAndCardId(userId, cardId);

        Double stability = null;
        Double difficulty = null;
        String state = "NEW";
        double elapsedDays = 0.0;
        double currentR = 1.0;

        if (progress != null) {
            BizUserProgress copy = new BizUserProgress();
            copy.setEaseFactor(progress.getEaseFactor());
            copy.setRepetitions(progress.getRepetitions());
            copy.setIntervalDays(progress.getIntervalDays());
            copy.setStatus(progress.getStatus());
            copy.setLastQuality(progress.getLastQuality());
            copy.setFsrsStability(progress.getFsrsStability());
            copy.setFsrsDifficulty(progress.getFsrsDifficulty());
            copy.setFsrsState(progress.getFsrsState());
            copy.setLastReviewTime(progress.getLastReviewTime());
            copy.setUpdateTime(progress.getUpdateTime());
            Sm2ToFsrsMigrator.populateIfMissing(copy);

            stability = copy.getFsrsStability();
            difficulty = copy.getFsrsDifficulty();
            state = copy.getFsrsState();
            elapsedDays = MemorySchedulerDispatcher.computeElapsedDays(copy, LocalDateTime.now());
            currentR = FsrsAlgorithm.retrievability(elapsedDays, stability);
        }

        FsrsCardPreviewVO vo = new FsrsCardPreviewVO();
        vo.setCardId(cardId);
        vo.setSchedulerAlgorithm(SchedulerAlgorithm.fromCode(profile.getSchedulerAlgorithm()).getCode());
        vo.setDesiredRetention(retention);
        vo.setCurrentRetrievabilityPercent(Math.round(currentR * 1000.0) / 10.0);
        vo.setCurrentStability(stability);
        vo.setCurrentDifficulty(difficulty);
        vo.setCurrentState(state);

        for (int g = 1; g <= 4; g++) {
            FsrsAlgorithm.FsrsResult r = FsrsAlgorithm.review(stability, difficulty, elapsedDays, g, retention);
            vo.getOptions().add(new FsrsCardPreviewVO.GradeOption(
                    g, GRADE_LABELS[g - 1], r.getIntervalDays(), r.getStability(), r.getDifficulty()));
        }
        return vo;
    }

    @Override
    public FsrsForecastVO forecastRetention(Long userId, Integer days, Double simulateRetention) {
        requireUser(userId);
        BizUserLearningProfile profile = getOrCreateProfile(userId);
        int horizon = (days == null) ? 14 : Math.max(7, Math.min(30, days));
        double targetR = simulateRetention != null
                ? FsrsAlgorithm.clampRetention(simulateRetention)
                : FsrsAlgorithm.clampRetention(profile.getDesiredRetention());

        List<BizUserProgress> allProgress = progressMapper.selectList(
                new LambdaQueryWrapper<BizUserProgress>().eq(BizUserProgress::getUserId, userId));

        FsrsForecastVO vo = new FsrsForecastVO();
        vo.setForecastDays(horizon);
        vo.setSimulatedRetention(targetR);
        vo.setTotalTrackedCards(allProgress.size());

        LocalDate today = LocalDate.now();
        LocalDateTime now = LocalDateTime.now();
        int[] dueBuckets = new int[horizon];
        double[] retentionSums = new double[horizon];

        for (BizUserProgress p : allProgress) {
            BizUserProgress temp = new BizUserProgress();
            temp.setEaseFactor(p.getEaseFactor());
            temp.setRepetitions(p.getRepetitions());
            temp.setIntervalDays(p.getIntervalDays());
            temp.setStatus(p.getStatus());
            temp.setLastQuality(p.getLastQuality());
            temp.setFsrsStability(p.getFsrsStability());
            temp.setFsrsDifficulty(p.getFsrsDifficulty());
            temp.setFsrsState(p.getFsrsState());
            temp.setLastReviewTime(p.getLastReviewTime());
            temp.setUpdateTime(p.getUpdateTime());
            Sm2ToFsrsMigrator.populateIfMissing(temp);

            double stability = temp.getFsrsStability() == null ? 1.0 : temp.getFsrsStability();
            double baseElapsed = MemorySchedulerDispatcher.computeElapsedDays(temp, now);
            int simInterval = FsrsAlgorithm.nextInterval(stability, targetR);
            int dueOffset = Math.max(0, (int) Math.round(simInterval - baseElapsed));
            if (dueOffset < horizon) {
                dueBuckets[dueOffset]++;
            }

            for (int d = 0; d < horizon; d++) {
                retentionSums[d] += FsrsAlgorithm.retrievability(baseElapsed + d, stability);
            }
        }

        int sumDue = 0;
        for (int d = 0; d < horizon; d++) {
            sumDue += dueBuckets[d];
            double avgR = allProgress.isEmpty()
                    ? 100.0
                    : Math.round((retentionSums[d] / allProgress.size()) * 1000.0) / 10.0;
            vo.getDailyItems().add(new FsrsForecastVO.DailyForecastItem(
                    today.plusDays(d).toString(), dueBuckets[d], avgR));
        }
        vo.setAvgDailyDue(Math.round((sumDue * 10.0) / horizon) / 10.0);
        return vo;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public FsrsMigrateResultVO migrateAndEnable(Long userId, FsrsSettingsDTO dto) {
        requireUser(userId);
        double retention = FsrsAlgorithm.clampRetention(dto == null ? null : dto.getDesiredRetention());
        List<BizUserProgress> list = progressMapper.selectList(
                new LambdaQueryWrapper<BizUserProgress>().eq(BizUserProgress::getUserId, userId));

        int migrated = 0;
        for (BizUserProgress p : list) {
            if (Sm2ToFsrsMigrator.populateIfMissing(p)) {
                progressMapper.updateById(p);
                migrated++;
            }
        }

        BizUserLearningProfile profile = getOrCreateProfile(userId);
        profile.setSchedulerAlgorithm(SchedulerAlgorithm.FSRS.getCode());
        profile.setDesiredRetention(retention);
        profileMapper.updateById(profile);

        return new FsrsMigrateResultVO(migrated, SchedulerAlgorithm.FSRS.getCode(), retention);
    }

    @Override
    public FsrsSettingsVO getSettings(Long userId) {
        requireUser(userId);
        BizUserLearningProfile profile = getOrCreateProfile(userId);
        return buildSettingsVO(userId, profile);
    }

    @Override
    public FsrsSettingsVO updateSettings(Long userId, FsrsSettingsDTO dto) {
        requireUser(userId);
        BizUserLearningProfile profile = getOrCreateProfile(userId);
        if (dto != null) {
            if (dto.getSchedulerAlgorithm() != null && !dto.getSchedulerAlgorithm().trim().isEmpty()) {
                profile.setSchedulerAlgorithm(SchedulerAlgorithm.fromCode(dto.getSchedulerAlgorithm()).getCode());
            }
            if (dto.getDesiredRetention() != null) {
                profile.setDesiredRetention(FsrsAlgorithm.clampRetention(dto.getDesiredRetention()));
            }
            profileMapper.updateById(profile);
        }
        return buildSettingsVO(userId, profile);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public FsrsCalibrateResultVO calibrate(Long userId) {
        requireUser(userId);
        List<BizStudyHistory> histories = studyHistoryMapper.selectList(
                new LambdaQueryWrapper<BizStudyHistory>()
                        .eq(BizStudyHistory::getUserId, userId)
                        .orderByAsc(BizStudyHistory::getCreateTime));
        List<FsrsCalibrator.ReviewSample> samples = buildReviewSamples(histories);
        FsrsCalibrateResultVO result = FsrsCalibrator.calibrate(samples);
        if (result.isCalibrated()) {
            BizUserLearningProfile profile = getOrCreateProfile(userId);
            profile.setFsrsCustomWeightsJson(FsrsCalibrator.toWeightsJson(result.getStabilityScaleFactor()));
            profile.setFsrsCalibratedAt(result.getCalibratedAt());
            profileMapper.updateById(profile);
        }
        return result;
    }

    private List<FsrsCalibrator.ReviewSample> buildReviewSamples(List<BizStudyHistory> histories) {
        List<FsrsCalibrator.ReviewSample> samples = new ArrayList<FsrsCalibrator.ReviewSample>();
        if (histories == null || histories.isEmpty()) {
            return samples;
        }
        Map<Long, LocalDateTime> lastTimeByCard = new HashMap<Long, LocalDateTime>();
        Map<Long, Double> stabilityByCard = new HashMap<Long, Double>();
        for (BizStudyHistory h : histories) {
            if (h.getCardId() == null || h.getCreateTime() == null) {
                continue;
            }
            int status = h.getStatus() == null ? 0 : h.getStatus();
            int grade = status == 0 ? 1 : (status == 1 ? 2 : 3);
            LocalDateTime prevTime = lastTimeByCard.get(h.getCardId());
            Double prevStability = stabilityByCard.get(h.getCardId());
            if (prevTime != null && prevStability != null) {
                double elapsedDays = Math.max(0.0, Duration.between(prevTime, h.getCreateTime()).toMinutes() / 1440.0);
                if (elapsedDays >= 0.05) {
                    samples.add(new FsrsCalibrator.ReviewSample(elapsedDays, prevStability, status >= 1));
                }
                FsrsAlgorithm.FsrsResult next = FsrsAlgorithm.review(prevStability, 5.0, elapsedDays, grade, FsrsAlgorithm.DEFAULT_RETENTION);
                stabilityByCard.put(h.getCardId(), next.getStability());
            } else {
                FsrsAlgorithm.FsrsResult init = FsrsAlgorithm.review(null, null, 0.0, grade, FsrsAlgorithm.DEFAULT_RETENTION);
                stabilityByCard.put(h.getCardId(), init.getStability());
            }
            lastTimeByCard.put(h.getCardId(), h.getCreateTime());
        }
        return samples;
    }

    private FsrsSettingsVO buildSettingsVO(Long userId, BizUserLearningProfile profile) {
        Long total = progressMapper.selectCount(
                new LambdaQueryWrapper<BizUserProgress>().eq(BizUserProgress::getUserId, userId));
        Long migrated = progressMapper.selectCount(
                new LambdaQueryWrapper<BizUserProgress>()
                        .eq(BizUserProgress::getUserId, userId)
                        .isNotNull(BizUserProgress::getFsrsStability));
        FsrsSettingsVO vo = new FsrsSettingsVO();
        vo.setSchedulerAlgorithm(SchedulerAlgorithm.fromCode(profile.getSchedulerAlgorithm()).getCode());
        vo.setDesiredRetention(FsrsAlgorithm.clampRetention(profile.getDesiredRetention()));
        vo.setTotalProgressCount(total == null ? 0L : total);
        vo.setMigratedCardCount(migrated == null ? 0L : migrated);
        return vo;
    }

    private BizUserLearningProfile getOrCreateProfile(Long userId) {
        BizUserLearningProfile profile = profileMapper.selectOne(
                new LambdaQueryWrapper<BizUserLearningProfile>()
                        .eq(BizUserLearningProfile::getUserId, userId));
        if (profile != null) {
            return profile;
        }
        profile = new BizUserLearningProfile();
        profile.setUserId(userId);
        profile.setActiveHourStart(20);
        profile.setActiveHourEnd(22);
        profile.setDailyReviewCap(30);
        profile.setReminderEnabled(1);
        profile.setReminderHour(20);
        profile.setQuietHourStart(23);
        profile.setQuietHourEnd(7);
        profile.setEmailReminderEnabled(0);
        profile.setPushReminderEnabled(1);
        profile.setSchedulerAlgorithm(SchedulerAlgorithm.SM2.getCode());
        profile.setDesiredRetention(FsrsAlgorithm.DEFAULT_RETENTION);
        profileMapper.insert(profile);
        return profile;
    }

    private void requireUser(Long userId) {
        if (userId == null) {
            throw new BusinessException("请先登录");
        }
    }
}
