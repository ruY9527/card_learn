package com.card.learn.module.learning.service.impl;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.card.learn.common.constant.AppConstants;
import com.card.learn.common.util.DateTimeParseUtil;
import com.card.learn.module.incentive.model.dto.AchievementCheckDTO;
import com.card.learn.module.incentive.model.dto.StreakInfoDTO;
import com.card.learn.module.incentive.service.StreakService;
import com.card.learn.module.learning.model.dto.AdminReviewPlanQueryDTO;
import com.card.learn.module.learning.model.dto.DeviceRegisterDTO;
import com.card.learn.module.learning.model.dto.SM2ReviewDTO;
import com.card.learn.module.learning.model.dto.SimpleReviewDTO;
import com.card.learn.module.learning.model.entity.BizStudyHistory;
import com.card.learn.module.learning.model.entity.BizUserProgress;
import com.card.learn.module.learning.mapper.BizStudyHistoryMapper;
import com.card.learn.module.learning.mapper.BizUserProgressMapper;
import com.card.learn.module.learning.service.DeviceService;
import com.card.learn.module.learning.service.IBizStudyHistoryService;
import com.card.learn.module.learning.service.ILearningService;
import com.card.learn.module.learning.service.IWeakPointService;
import com.card.learn.module.learning.service.ReviewPlanService;
import com.card.learn.module.learning.algorithm.SM2Algorithm;
import com.card.learn.module.learning.algorithm.SmartReviewProgressUtil;
import com.card.learn.module.learning.model.vo.AdminReviewPlanVO;
import com.card.learn.module.learning.model.vo.ReviewPlanVO;
import com.card.learn.module.learning.model.vo.ReviewResultVO;
import com.card.learn.module.learning.model.vo.SM2ProgressVO;
import com.card.learn.module.learning.model.vo.SubjectProgressVO;
import com.card.learn.module.learning.model.vo.SubjectStatusCountVO;
import com.card.learn.module.learning.model.vo.SubjectTotalVO;
import com.card.learn.module.learning.model.vo.UserStreakVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 学习服务实现
 * <p>
 * 只负责 SM-2 复习编排、科目进度与学习统计；复习计划读写委派 {@link ReviewPlanService}，
 * 设备注册委派 {@link DeviceService}，日期解析走 {@link DateTimeParseUtil}。
 * </p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class LearningServiceImpl implements ILearningService {

    /** SM-2 质量分：完全忘记 */
    private static final int QUALITY_FORGOTTEN = 0;

    /** SM-2 质量分：模糊（视为失败，重置间隔） */
    private static final int QUALITY_VAGUE = 2;

    /** SM-2 质量分：掌握 */
    private static final int QUALITY_MASTERED = 5;

    /** 状态：未学 */
    private static final int STATUS_UNLEARNED = 0;

    /** 状态：模糊 */
    private static final int STATUS_MIXED = 1;

    /** 状态：掌握 */
    private static final int STATUS_MASTERED = 2;

    /** 判定掌握的最小 quality */
    private static final int QUALITY_MASTER_THRESHOLD = 3;

    /** 判定模糊的最小 quality */
    private static final int QUALITY_MIXED_THRESHOLD = 1;

    /** 掌握度百分比换算 */
    private static final double PERCENT_SCALE = 1000.0;

    /** 掌握度保留一位小数 */
    private static final double PERCENT_ROUND = 10.0;

    private final BizUserProgressMapper progressMapper;

    private final BizStudyHistoryMapper studyHistoryMapper;

    private final IBizStudyHistoryService studyHistoryService;

    private final IWeakPointService weakPointService;

    private final LearningIncentiveSupport incentiveSupport;

    private final ReviewPlanService reviewPlanService;

    private final DeviceService deviceService;

    private final StreakService streakService;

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
        // 1. 根据 quality 映射 status: >=3 为掌握(2), 1-2 为模糊(1), 0 为未学(0)
        int status;
        if (dto.getQuality() >= QUALITY_MASTER_THRESHOLD) {
            status = STATUS_MASTERED;
        } else if (dto.getQuality() >= QUALITY_MIXED_THRESHOLD) {
            status = STATUS_MIXED;
        } else {
            status = STATUS_UNLEARNED;
        }

        // 2. 解析下次复习时间（支持多种格式）
        LocalDateTime nextReviewTime = DateTimeParseUtil.parseFlexible(dto.getNextReviewTime());

        // 3. 写入用户进度
        BizUserProgress progress = progressMapper.selectByUserIdAndCardId(dto.getUserId(), dto.getCardId());
        if (progress == null) {
            progress = new BizUserProgress();
            progress.setUserId(dto.getUserId());
            progress.setCardId(dto.getCardId());
            progress.setStatus(status);
            progress.setNextReviewTime(nextReviewTime);
            progress.setEaseFactor(dto.getEaseFactor());
            progress.setRepetitions(dto.getRepetitions());
            progress.setIntervalDays(dto.getInterval());
            SmartReviewProgressUtil.apply(progress, dto.getQuality(), dto.getInterval(), LocalDate.now());
            progressMapper.insert(progress);
        } else {
            progress.setStatus(status);
            progress.setNextReviewTime(nextReviewTime);
            progress.setEaseFactor(dto.getEaseFactor());
            progress.setRepetitions(dto.getRepetitions());
            progress.setIntervalDays(dto.getInterval());
            SmartReviewProgressUtil.apply(progress, dto.getQuality(), dto.getInterval(), LocalDate.now());
            progressMapper.updateById(progress);
        }

        // 4. 完成历史待复习计划并创建新计划
        reviewPlanService.completePending(dto.getUserId(), dto.getCardId(), dto.getQuality());
        reviewPlanService.createNextPlan(dto.getUserId(), dto.getCardId(), nextReviewTime);

        // 5. 记录学习历史
        BizStudyHistory history = new BizStudyHistory();
        history.setUserId(dto.getUserId());
        history.setCardId(dto.getCardId());
        history.setStatus(status);
        history.setCreateTime(LocalDateTime.now());
        studyHistoryMapper.insert(history);

        // 6. 更新连续学习记录
        incentiveSupport.updateLearningStreak(dto.getUserId());

        // 7. 记录薄弱点
        weakPointService.recordWeakPoint(dto.getUserId(), dto.getCardId(), status);

        // 8. 激励系统：幂等发放经验 + 检查成就
        incentiveSupport.applyIncentives(dto.getUserId(), dto.getCardId(), status);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public ReviewResultVO submitSimpleReview(SimpleReviewDTO dto) {
        // 1. status -> SM-2 quality：0未学->0，1模糊->2（失败，重置间隔），2掌握->5
        int quality;
        switch (dto.getStatus()) {
            case STATUS_UNLEARNED:
                quality = QUALITY_FORGOTTEN;
                break;
            case STATUS_MIXED:
                quality = QUALITY_VAGUE;
                break;
            case STATUS_MASTERED:
                quality = QUALITY_MASTERED;
                break;
            default:
                quality = QUALITY_VAGUE;
        }

        // 2. 加载当前 SM-2 状态
        BizUserProgress progress = progressMapper.selectByUserIdAndCardId(dto.getUserId(), dto.getCardId());

        double currentEf = AppConstants.SM2_DEFAULT_EASE_FACTOR;
        int currentReps = AppConstants.SM2_DEFAULT_REPETITIONS;
        int currentInterval = AppConstants.SM2_DEFAULT_INTERVAL;

        if (progress != null) {
            if (progress.getEaseFactor() != null) {
                currentEf = progress.getEaseFactor();
            }
            if (progress.getRepetitions() != null) {
                currentReps = progress.getRepetitions();
            }
            if (progress.getIntervalDays() != null) {
                currentInterval = progress.getIntervalDays();
            }
        }

        // 3. 计算 SM-2
        SM2Algorithm.SM2Result sm2Result = SM2Algorithm.calculate(quality, currentEf, currentReps, currentInterval);

        // 4. 更新用户进度
        LocalDateTime nextReviewTime = LocalDateTime.now().plusDays(sm2Result.getInterval());

        if (progress == null) {
            progress = new BizUserProgress();
            progress.setUserId(dto.getUserId());
            progress.setCardId(dto.getCardId());
            progress.setStatus(dto.getStatus());
            progress.setNextReviewTime(nextReviewTime);
            progress.setEaseFactor(sm2Result.getEaseFactor());
            progress.setRepetitions(sm2Result.getRepetitions());
            progress.setIntervalDays(sm2Result.getInterval());
            SmartReviewProgressUtil.apply(progress, quality, sm2Result.getInterval(), LocalDate.now());
            progressMapper.insert(progress);
        } else {
            progress.setStatus(dto.getStatus());
            progress.setNextReviewTime(nextReviewTime);
            progress.setEaseFactor(sm2Result.getEaseFactor());
            progress.setRepetitions(sm2Result.getRepetitions());
            progress.setIntervalDays(sm2Result.getInterval());
            SmartReviewProgressUtil.apply(progress, quality, sm2Result.getInterval(), LocalDate.now());
            progressMapper.updateById(progress);
        }

        // 5. 完成历史待复习计划并创建新计划
        reviewPlanService.completePending(dto.getUserId(), dto.getCardId(), quality);
        reviewPlanService.createNextPlan(dto.getUserId(), dto.getCardId(), nextReviewTime);

        // 6. 记录学习历史
        BizStudyHistory history = new BizStudyHistory();
        history.setUserId(dto.getUserId());
        history.setCardId(dto.getCardId());
        history.setStatus(dto.getStatus());
        history.setSource(dto.getSource());
        history.setCreateTime(LocalDateTime.now());
        studyHistoryMapper.insert(history);

        // 7. 更新连续学习记录
        incentiveSupport.updateLearningStreak(dto.getUserId());

        // 8. 记录薄弱点
        weakPointService.recordWeakPoint(dto.getUserId(), dto.getCardId(), dto.getStatus());

        // 9. 激励系统
        incentiveSupport.applyIncentives(dto.getUserId(), dto.getCardId(), dto.getStatus());

        // 10. 构建返回结果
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
        // 1. 查询各科目卡片总数与各状态进度数
        List<SubjectTotalVO> totals = reviewPlanService.listSubjectTotals();
        List<SubjectStatusCountVO> statusCounts = reviewPlanService.listSubjectStatusCounts(userId);

        // 2. 组装状态映射 subjectId -> (status -> count)
        Map<Long, Map<Integer, Integer>> statusMap = new HashMap<>();
        for (SubjectStatusCountVO statusCount : statusCounts) {
            if (statusCount.getStatus() == null) {
                continue;
            }
            Map<Integer, Integer> inner = statusMap.get(statusCount.getSubjectId());
            if (inner == null) {
                inner = new HashMap<>();
                statusMap.put(statusCount.getSubjectId(), inner);
            }
            inner.put(statusCount.getStatus(), statusCount.getCount());
        }

        // 3. 计算掌握度
        List<SubjectProgressVO> result = new ArrayList<>();
        for (SubjectTotalVO total : totals) {
            if (total.getTotalCards() == null || total.getTotalCards() == 0) {
                continue;
            }

            SubjectProgressVO vo = new SubjectProgressVO();
            vo.setSubjectId(total.getSubjectId());
            vo.setSubjectName(total.getSubjectName());
            vo.setMajorId(total.getMajorId());
            vo.setMajorName(total.getMajorName());
            vo.setTotalCards(total.getTotalCards());

            Map<Integer, Integer> statusCount = statusMap.get(total.getSubjectId());
            int masteredCount = 0;
            int mixedCount = 0;
            if (statusCount != null) {
                Integer mastered = statusCount.get(STATUS_MASTERED);
                masteredCount = mastered != null ? mastered : 0;
                Integer mixed = statusCount.get(STATUS_MIXED);
                mixedCount = mixed != null ? mixed : 0;
            }
            int learnedCount = mixedCount + masteredCount;

            vo.setMasteredCount(masteredCount);
            vo.setLearnedCount(learnedCount);

            double masteryRate = Math.round(masteredCount * PERCENT_SCALE / total.getTotalCards()) / PERCENT_ROUND;
            vo.setMasteryRate(masteryRate);

            result.add(vo);
        }
        return result;
    }

    @Override
    public UserStreakVO getLearningStats(Long userId) {
        UserStreakVO vo = new UserStreakVO();

        // 连续记录（断签则展示归零）
        StreakInfoDTO streak = streakService.getStreak(userId);
        if (streak != null) {
            int currentStreak = streak.getCurrentStreak() != null ? streak.getCurrentStreak() : 0;
            LocalDate lastStudyDate = streak.getLastStudyDate();
            if (lastStudyDate != null && lastStudyDate.isBefore(LocalDate.now().minusDays(1))) {
                currentStreak = 0;
            }
            vo.setCurrentStreak(currentStreak);
            vo.setLongestStreak(streak.getLongestStreak() != null ? streak.getLongestStreak() : 0);
            vo.setTotalStudyDays(streak.getTotalDays() != null ? streak.getTotalDays() : 0);
        } else {
            vo.setCurrentStreak(0);
            vo.setLongestStreak(0);
            vo.setTotalStudyDays(0);
        }

        // 今日学习统计
        LocalDate today = LocalDate.now();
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
}
