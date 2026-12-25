package com.card.learn.module.learning.service.impl;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.card.learn.common.constant.AppConstants;
import com.card.learn.common.constant.StudyStatus;
import com.card.learn.common.util.DateTimeParseUtil;
import com.card.learn.module.incentive.service.StreakService;
import com.card.learn.module.learning.algorithm.MemorySchedulerDispatcher;
import com.card.learn.module.learning.algorithm.SM2Algorithm;
import com.card.learn.module.learning.algorithm.SmartReviewProgressUtil;
import com.card.learn.module.learning.mapper.BizStudyHistoryMapper;
import com.card.learn.module.learning.mapper.BizUserProgressMapper;
import com.card.learn.module.learning.model.dto.AdminReviewPlanQueryDTO;
import com.card.learn.module.learning.model.dto.DeviceRegisterDTO;
import com.card.learn.module.learning.model.dto.SM2ReviewDTO;
import com.card.learn.module.learning.model.dto.SimpleReviewDTO;
import com.card.learn.module.learning.model.entity.BizStudyHistory;
import com.card.learn.module.learning.model.entity.BizUserProgress;
import com.card.learn.module.learning.model.vo.AdminReviewPlanVO;
import com.card.learn.module.learning.model.vo.ReviewPlanVO;
import com.card.learn.module.learning.model.vo.ReviewResultVO;
import com.card.learn.module.learning.model.vo.SM2ProgressVO;
import com.card.learn.module.learning.model.vo.SubjectProgressVO;
import com.card.learn.module.learning.model.vo.UserStreakVO;
import com.card.learn.module.learning.service.DeviceService;
import com.card.learn.module.learning.service.IBizStudyHistoryService;
import com.card.learn.module.learning.service.ILearningService;
import com.card.learn.module.learning.service.IWeakPointService;
import com.card.learn.module.learning.service.ReviewPlanService;
import com.card.learn.module.learning.support.LearningStatsCalculator;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 学习服务实现
 * <p>
 * 只负责 SM-2/FSRS 复习编排、科目进度与学习统计；复习计划读写委派 {@link ReviewPlanService}，
 * 设备注册委派 {@link DeviceService}，纯计算委派 {@link LearningStatsCalculator}。
 * </p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class LearningServiceImpl implements ILearningService {

    private static final int STATUS_MIXED = 1;
    private static final int STATUS_MASTERED = StudyStatus.MASTERED.getCode();

    private final BizUserProgressMapper progressMapper;
    private final BizStudyHistoryMapper studyHistoryMapper;
    private final IBizStudyHistoryService studyHistoryService;
    private final IWeakPointService weakPointService;
    private final LearningIncentiveSupport incentiveSupport;
    private final ReviewPlanService reviewPlanService;
    private final DeviceService deviceService;
    private final StreakService streakService;
    private final MemorySchedulerDispatcher memorySchedulerDispatcher;

    @Override
    public SM2ProgressVO getSM2Progress(Long userId, Long cardId) {
        BizUserProgress progress = progressMapper.selectByUserIdAndCardId(userId, cardId);
        SM2ProgressVO vo = new SM2ProgressVO();
        vo.setCardId(cardId);
        if (progress != null) {
            vo.setEaseFactor(progress.getEaseFactor() != null
                    ? progress.getEaseFactor() : AppConstants.SM2_DEFAULT_EASE_FACTOR);
            vo.setRepetitions(progress.getRepetitions() != null
                    ? progress.getRepetitions() : AppConstants.SM2_DEFAULT_REPETITIONS);
            vo.setInterval(progress.getIntervalDays() != null
                    ? progress.getIntervalDays() : AppConstants.SM2_DEFAULT_INTERVAL);
            vo.setNextReviewTime(progress.getNextReviewTime());
        } else {
            vo.setEaseFactor(AppConstants.SM2_DEFAULT_EASE_FACTOR);
            vo.setRepetitions(AppConstants.SM2_DEFAULT_REPETITIONS);
            vo.setInterval(AppConstants.SM2_DEFAULT_INTERVAL);
        }
        return vo;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void submitReview(SM2ReviewDTO dto) {
        int status = LearningStatsCalculator.mapQualityToStatus(dto.getQuality());
        LocalDateTime nextReviewTime = DateTimeParseUtil.parseFlexible(dto.getNextReviewTime());

        BizUserProgress progress = progressMapper.selectByUserIdAndCardId(dto.getUserId(), dto.getCardId());
        boolean isNew = progress == null;
        if (isNew) {
            progress = new BizUserProgress();
            progress.setUserId(dto.getUserId());
            progress.setCardId(dto.getCardId());
        }
        progress.setStatus(status);
        progress.setNextReviewTime(nextReviewTime);
        progress.setEaseFactor(dto.getEaseFactor());
        progress.setRepetitions(dto.getRepetitions());
        progress.setIntervalDays(dto.getInterval());
        SmartReviewProgressUtil.apply(progress, dto.getQuality(), dto.getInterval(), LocalDate.now());
        if (isNew) {
            progressMapper.insert(progress);
        } else {
            progressMapper.updateById(progress);
        }

        recordReviewSideEffects(dto.getUserId(), dto.getCardId(), status, dto.getQuality(), null, nextReviewTime);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public ReviewResultVO submitSimpleReview(SimpleReviewDTO dto) {
        int quality = LearningStatsCalculator.mapStatusToQuality(dto.getStatus());
        SM2Algorithm.SM2Result sm2Result = memorySchedulerDispatcher.scheduleAndSave(
                dto.getUserId(), dto.getCardId(), dto.getStatus(), quality);
        LocalDateTime nextReviewTime = LocalDateTime.now().plusDays(sm2Result.getInterval());

        recordReviewSideEffects(dto.getUserId(), dto.getCardId(), dto.getStatus(), quality, dto.getSource(), nextReviewTime);

        ReviewResultVO result = new ReviewResultVO();
        result.setCardId(dto.getCardId());
        result.setStatus(dto.getStatus());
        result.setEaseFactor(sm2Result.getEaseFactor());
        result.setRepetitions(sm2Result.getRepetitions());
        result.setIntervalDays(sm2Result.getInterval());
        result.setNextReviewTime(nextReviewTime);
        return result;
    }

    @Override
    public List<ReviewPlanVO> getReviewPlan(Long userId) {
        return reviewPlanService.getReviewPlan(userId);
    }

    @Override
    public List<SubjectProgressVO> getSubjectProgress(Long userId) {
        return LearningStatsCalculator.buildSubjectProgressList(
                reviewPlanService.listSubjectTotals(),
                reviewPlanService.listSubjectStatusCounts(userId));
    }

    @Override
    public UserStreakVO getLearningStats(Long userId) {
        UserStreakVO vo = new UserStreakVO();
        LocalDate today = LocalDate.now();
        LearningStatsCalculator.applyStreakInfo(vo, streakService.getStreak(userId), today);

        LocalDateTime startOfDay = today.atStartOfDay();
        LocalDateTime endOfDay = today.plusDays(1).atStartOfDay();
        Long masteredToday = progressMapper.countByCondition(userId, STATUS_MASTERED, STATUS_MASTERED,
                startOfDay, endOfDay);
        vo.setMasteredToday(masteredToday != null ? masteredToday.intValue() : 0);

        Long learnedToday = progressMapper.countByCondition(userId, STATUS_MIXED, null, startOfDay, endOfDay);
        vo.setLearnedToday(learnedToday != null ? learnedToday.intValue() : 0);
        return vo;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void registerDevice(DeviceRegisterDTO dto) {
        deviceService.registerDevice(dto);
    }

    @Override
    public Page<AdminReviewPlanVO> getAdminReviewPlan(AdminReviewPlanQueryDTO queryDTO) {
        return reviewPlanService.getAdminReviewPlan(queryDTO);
    }

    private void recordReviewSideEffects(Long userId, Long cardId, int status, int quality,
                                         String source, LocalDateTime nextReviewTime) {
        reviewPlanService.completePending(userId, cardId, quality);
        reviewPlanService.createNextPlan(userId, cardId, nextReviewTime);

        BizStudyHistory history = new BizStudyHistory();
        history.setUserId(userId);
        history.setCardId(cardId);
        history.setStatus(status);
        history.setSource(source);
        history.setCreateTime(LocalDateTime.now());
        studyHistoryMapper.insert(history);

        incentiveSupport.updateLearningStreak(userId);
        weakPointService.recordWeakPoint(userId, cardId, status);
        incentiveSupport.applyIncentives(userId, cardId, status);
    }
}
