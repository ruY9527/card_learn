package com.card.learn.service.impl;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.card.learn.dto.AdminReviewPlanQueryDTO;
import com.card.learn.dto.DeviceRegisterDTO;
import com.card.learn.dto.SimpleReviewDTO;
import com.card.learn.dto.SM2ReviewDTO;
import com.card.learn.util.SM2Algorithm;
import com.card.learn.entity.*;
import com.card.learn.mapper.*;
import com.card.learn.common.AppConstants;
import com.card.learn.common.AppMessages;
import com.card.learn.dto.AchievementCheckDTO;
import com.card.learn.service.IBizStudyHistoryService;
import com.card.learn.service.IIncentiveService;
import com.card.learn.service.ILearningService;
import com.card.learn.service.IWeakPointService;
import com.card.learn.vo.*;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;

/**
 * 学习服务实现
 */
@Slf4j
@Service
public class LearningServiceImpl implements ILearningService {

    @Autowired
    private BizUserProgressMapper progressMapper;

    @Autowired
    private BizReviewPlanMapper reviewPlanMapper;

    @Autowired
    private BizLearningStreakMapper streakMapper;

    @Autowired
    private BizUserDeviceMapper deviceMapper;

    @Autowired
    private BizStudyHistoryMapper studyHistoryMapper;

    @Autowired
    private IBizStudyHistoryService studyHistoryService;

    @Autowired
    private IIncentiveService incentiveService;

    @Autowired
    private IWeakPointService weakPointService;

    @Override
    public SM2ProgressVO getSM2Progress(Long userId, Long cardId) {
        BizUserProgress progress = progressMapper.selectByUserIdAndCardId(userId, cardId);

        SM2ProgressVO vo = new SM2ProgressVO();
        vo.setCardId(cardId);

        if (progress != null) {
            vo.setEaseFactor(progress.getEaseFactor() != null ? progress.getEaseFactor() : AppConstants.SM2_DEFAULT_EASE_FACTOR);
            vo.setRepetitions(progress.getRepetitions() != null ? progress.getRepetitions() : AppConstants.SM2_DEFAULT_REPETITIONS);
            vo.setInterval(progress.getIntervalDays() != null ? progress.getIntervalDays() : AppConstants.SM2_DEFAULT_INTERVAL);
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
        // 1. 更新用户进度
        BizUserProgress progress = progressMapper.selectByUserIdAndCardId(dto.getUserId(), dto.getCardId());

        // 根据quality映射status: >=3为掌握(2), 1-2为模糊(1), 0为未学(0)
        int status = dto.getQuality() >= 3 ? 2 : (dto.getQuality() >= 1 ? 1 : 0);

        // 支持多种时间格式：yyyy-MM-dd HH:mm:ss、ISO 8601（带T和时区）
        LocalDateTime nextReviewTime;
        String timeStr = dto.getNextReviewTime();
        try {
            nextReviewTime = LocalDateTime.parse(timeStr, DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"));
        } catch (Exception e) {
            log.debug("日期格式不匹配 yyyy-MM-dd HH:mm:ss, 尝试下一种格式: {}", timeStr);
            try {
                nextReviewTime = LocalDateTime.parse(timeStr, DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss"));
            } catch (Exception e2) {
                log.debug("日期格式不匹配 yyyy-MM-dd'T'HH:mm:ss, 尝试ISO_ZONED_DATE_TIME: {}", timeStr);
                // 保留时区语义：先换算到系统默认时区再取本地时间，直接 toLocalDateTime 会丢失时区偏移
                nextReviewTime = ZonedDateTime.parse(timeStr, DateTimeFormatter.ISO_ZONED_DATE_TIME)
                        .withZoneSameInstant(ZoneId.systemDefault()).toLocalDateTime();
            }
        }

        if (progress == null) {
            progress = new BizUserProgress();
            progress.setUserId(dto.getUserId());
            progress.setCardId(dto.getCardId());
            progress.setStatus(status);
            progress.setNextReviewTime(nextReviewTime);
            progress.setEaseFactor(dto.getEaseFactor());
            progress.setRepetitions(dto.getRepetitions());
            progress.setIntervalDays(dto.getInterval());
            progressMapper.insert(progress);
        } else {
            progress.setStatus(status);
            progress.setNextReviewTime(nextReviewTime);
            progress.setEaseFactor(dto.getEaseFactor());
            progress.setRepetitions(dto.getRepetitions());
            progress.setIntervalDays(dto.getInterval());
            progressMapper.updateById(progress);
        }

        // 2. 批量完成所有待复习计划（原来只 LIMIT 1 更新一条，并发下重复 pending 会滞留）
        reviewPlanMapper.completePendingByUserAndCard(dto.getUserId(), dto.getCardId(), LocalDateTime.now(), dto.getQuality());

        // 创建新的复习计划
        BizReviewPlan newPlan = new BizReviewPlan();
        newPlan.setUserId(dto.getUserId());
        newPlan.setCardId(dto.getCardId());
        newPlan.setScheduledDate(nextReviewTime.toLocalDate());
        newPlan.setStatus(AppConstants.REVIEW_PLAN_PENDING);
        reviewPlanMapper.insert(newPlan);

        // 3. 记录学习历史
        BizStudyHistory history = new BizStudyHistory();
        history.setUserId(dto.getUserId());
        history.setCardId(dto.getCardId());
        history.setStatus(status);
        history.setCreateTime(LocalDateTime.now());
        studyHistoryMapper.insert(history);

        // 4. 更新学习连续记录
        updateLearningStreak(dto.getUserId());

        // 5. 记录薄弱点（与 submitSimpleReview 一致）
        weakPointService.recordWeakPoint(dto.getUserId(), dto.getCardId(), status);

        // 6. 激励系统：幂等发放经验（防重复提交刷经验）+ 检查成就
        applyIncentives(dto.getUserId(), dto.getCardId(), status);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public ReviewResultVO submitSimpleReview(SimpleReviewDTO dto) {
        // 1. 映射 status -> SM-2 quality: 0未学->0, 1模糊->2(失败，重置间隔), 2掌握->5
        // 原来模糊映射为 quality=3 会被 SM-2 视为成功并拉长间隔，与"模糊"语义矛盾
        int quality;
        switch (dto.getStatus()) {
            case 0:
                quality = 0;
                break;
            case 1:
                quality = 2;
                break;
            case 2:
                quality = 5;
                break;
            default:
                quality = 2;
        }

        // 2. 加载当前 SM-2 状态
        BizUserProgress progress = progressMapper.selectByUserIdAndCardId(dto.getUserId(), dto.getCardId());

        double currentEF = AppConstants.SM2_DEFAULT_EASE_FACTOR;
        int currentReps = AppConstants.SM2_DEFAULT_REPETITIONS;
        int currentInterval = AppConstants.SM2_DEFAULT_INTERVAL;

        if (progress != null) {
            if (progress.getEaseFactor() != null) {
                currentEF = progress.getEaseFactor();
            }
            if (progress.getRepetitions() != null) {
                currentReps = progress.getRepetitions();
            }
            if (progress.getIntervalDays() != null) {
                currentInterval = progress.getIntervalDays();
            }
        }

        // 3. 计算 SM-2
        SM2Algorithm.SM2Result sm2Result = SM2Algorithm.calculate(quality, currentEF, currentReps, currentInterval);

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
            progressMapper.insert(progress);
        } else {
            progress.setStatus(dto.getStatus());
            progress.setNextReviewTime(nextReviewTime);
            progress.setEaseFactor(sm2Result.getEaseFactor());
            progress.setRepetitions(sm2Result.getRepetitions());
            progress.setIntervalDays(sm2Result.getInterval());
            progressMapper.updateById(progress);
        }

        // 5. 批量完成所有待复习计划，避免并发重复 pending 滞留
        reviewPlanMapper.completePendingByUserAndCard(dto.getUserId(), dto.getCardId(), LocalDateTime.now(), quality);

        BizReviewPlan newPlan = new BizReviewPlan();
        newPlan.setUserId(dto.getUserId());
        newPlan.setCardId(dto.getCardId());
        newPlan.setScheduledDate(nextReviewTime.toLocalDate());
        newPlan.setStatus(AppConstants.REVIEW_PLAN_PENDING);
        reviewPlanMapper.insert(newPlan);

        // 6. 记录学习历史
        BizStudyHistory history = new BizStudyHistory();
        history.setUserId(dto.getUserId());
        history.setCardId(dto.getCardId());
        history.setStatus(dto.getStatus());
        history.setSource(dto.getSource());
        history.setCreateTime(LocalDateTime.now());
        studyHistoryMapper.insert(history);

        // 7. 更新学习连续记录
        updateLearningStreak(dto.getUserId());

        // 8. 记录薄弱点
        weakPointService.recordWeakPoint(dto.getUserId(), dto.getCardId(), dto.getStatus());

        // 9. 激励系统：幂等发放经验（防重复提交刷经验）+ 检查成就，统一走公共方法
        applyIncentives(dto.getUserId(), dto.getCardId(), dto.getStatus());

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
        List<ReviewPlanVO> plans = reviewPlanMapper.selectReviewPlan(userId, LocalDate.now());

        // 按 cardId 去重，保留 scheduledDate 最早的
        Map<Long, ReviewPlanVO> dedupMap = new LinkedHashMap<>();
        for (ReviewPlanVO plan : plans) {
            dedupMap.putIfAbsent(plan.getCardId(), plan);
        }
        List<ReviewPlanVO> deduped = new ArrayList<>(dedupMap.values());

        // 批量查询学习次数
        List<Long> cardIds = deduped.stream().map(ReviewPlanVO::getCardId).collect(Collectors.toList());
        Map<Long, Integer> countMap = studyHistoryService.batchGetStudyCount(userId, cardIds);
        for (ReviewPlanVO plan : deduped) {
            plan.setStudyCount(countMap.getOrDefault(plan.getCardId(), 0));
        }

        return deduped;
    }

    @Override
    public List<SubjectProgressVO> getSubjectProgress(Long userId) {
        // 1. 查询各科目卡片总数
        List<SubjectTotalVO> totals = reviewPlanMapper.selectSubjectCardTotals();

        // 2. 查询各科目各状态进度数
        List<SubjectStatusCountVO> statusCounts = reviewPlanMapper.selectSubjectStatusCounts(userId);

        // 3. Java代码计算掌握度
        Map<Long, SubjectTotalVO> totalMap = totals.stream()
            .collect(Collectors.toMap(SubjectTotalVO::getSubjectId, t -> t));

        Map<Long, Map<Integer, Integer>> statusMap = statusCounts.stream()
            .collect(Collectors.groupingBy(
                SubjectStatusCountVO::getSubjectId,
                Collectors.toMap(SubjectStatusCountVO::getStatus, SubjectStatusCountVO::getCount)
            ));

        List<SubjectProgressVO> result = new ArrayList<>();
        for (SubjectTotalVO total : totals) {
            if (total.getTotalCards() == null || total.getTotalCards() == 0) continue;

            SubjectProgressVO vo = new SubjectProgressVO();
            vo.setSubjectId(total.getSubjectId());
            vo.setSubjectName(total.getSubjectName());
            vo.setMajorId(total.getMajorId());
            vo.setMajorName(total.getMajorName());
            vo.setTotalCards(total.getTotalCards());

            Map<Integer, Integer> statusCount = statusMap.getOrDefault(total.getSubjectId(), Map.of());
            int masteredCount = statusCount.getOrDefault(2, 0);
            int learnedCount = statusCount.getOrDefault(1, 0) + masteredCount;

            vo.setMasteredCount(masteredCount);
            vo.setLearnedCount(learnedCount);

            double masteryRate = Math.round(masteredCount * 1000.0 / total.getTotalCards()) / 10.0;
            vo.setMasteryRate(masteryRate);

            result.add(vo);
        }
        return result;
    }

    @Override
    public UserStreakVO getLearningStats(Long userId) {
        UserStreakVO vo = new UserStreakVO();

        // 获取连续记录
        BizLearningStreak streak = streakMapper.selectByUserId(userId);

        if (streak != null) {
            // 断签校验：最后学习日期不是今天或昨天，则当前连击应归零（展示层不能沿用过期连击）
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

        Long masteredToday = progressMapper.countByCondition(userId, 2, 2, startOfDay, endOfDay);
        vo.setMasteredToday(masteredToday.intValue());

        Long learnedToday = progressMapper.countByCondition(userId, 1, null, startOfDay, endOfDay);
        vo.setLearnedToday(learnedToday.intValue());

        return vo;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void registerDevice(DeviceRegisterDTO dto) {
        BizUserDevice device = deviceMapper.selectByDeviceToken(dto.getDeviceToken());

        if (device == null) {
            device = new BizUserDevice();
            device.setUserId(dto.getUserId());
            device.setDeviceToken(dto.getDeviceToken());
            device.setDeviceType(dto.getDeviceType());
            device.setPushEnabled(AppConstants.PUSH_ENABLED);
            device.setLastActiveTime(LocalDateTime.now());
            deviceMapper.insert(device);
        } else {
            device.setUserId(dto.getUserId());
            device.setLastActiveTime(LocalDateTime.now());
            deviceMapper.updateById(device);
        }
    }

    @Override
    public Page<AdminReviewPlanVO> getAdminReviewPlan(AdminReviewPlanQueryDTO queryDTO) {
        Page<AdminReviewPlanVO> page = new Page<>(queryDTO.getPageNum(), queryDTO.getPageSize());
        Page<AdminReviewPlanVO> result = reviewPlanMapper.selectAdminReviewPlan(page, queryDTO.getUserId(), queryDTO.getStatus(), queryDTO.getScheduledDateStart(), queryDTO.getScheduledDateEnd());

        // 按 userId+cardId 去重，保留 scheduledDate 最新的
        Map<String, AdminReviewPlanVO> dedupMap = new LinkedHashMap<>();
        for (AdminReviewPlanVO vo : result.getRecords()) {
            String key = vo.getUserId() + "_" + vo.getCardId();
            // 因为 SQL 按 scheduledDate DESC 排序，第一个就是最新的
            dedupMap.putIfAbsent(key, vo);
        }
        List<AdminReviewPlanVO> deduped = new ArrayList<>(dedupMap.values());

        // 批量查询学习次数（按用户分组）
        Map<Long, List<Long>> userCardMap = new HashMap<>();
        for (AdminReviewPlanVO vo : deduped) {
            userCardMap.computeIfAbsent(vo.getUserId(), k -> new ArrayList<>()).add(vo.getCardId());
        }
        for (Map.Entry<Long, List<Long>> entry : userCardMap.entrySet()) {
            Map<Long, Integer> countMap = studyHistoryService.batchGetStudyCount(entry.getKey(), entry.getValue());
            for (AdminReviewPlanVO vo : deduped) {
                if (vo.getUserId().equals(entry.getKey())) {
                    vo.setStudyCount(countMap.getOrDefault(vo.getCardId(), 0));
                }
            }
        }

        result.setRecords(deduped);
        // 不要用页内去重后的 deduped.size() 覆盖分页 total：total 是全量记录数，覆盖会导致分页总数错乱
        return result;
    }

    /**
     * 统一激励副作用：幂等发放学习/掌握经验并检查成就。
     * 供三条学习路径（submitReview/submitSimpleReview/小程序进度）复用，避免重复提交刷经验。
     */
    private void applyIncentives(Long userId, Long cardId, Integer status) {
        if (userId == null || cardId == null) {
            return;
        }
        String cardIdStr = String.valueOf(cardId);
        incentiveService.awardExpOnce(userId, AppConstants.EXP_REWARD_STUDY,
                AppConstants.EXP_SOURCE_STUDY, cardIdStr, AppMessages.STUDY_CARD);
        if (status != null && status == 2) {
            incentiveService.awardExpOnce(userId, AppConstants.EXP_REWARD_MASTER,
                    AppConstants.EXP_SOURCE_MASTER, cardIdStr, AppMessages.MASTER_CARD);
        }
        AchievementCheckDTO checkDTO = new AchievementCheckDTO();
        checkDTO.setUserId(userId);
        checkDTO.setActionType(AppConstants.ACTION_TYPE_LEARN);
        checkDTO.setSourceId(cardIdStr);
        incentiveService.checkAndUnlockAchievement(checkDTO);
        if (status != null && status == 2) {
            AchievementCheckDTO masterCheckDTO = new AchievementCheckDTO();
            masterCheckDTO.setUserId(userId);
            masterCheckDTO.setActionType(AppConstants.ACTION_TYPE_MASTER);
            masterCheckDTO.setSourceId(cardIdStr);
            incentiveService.checkAndUnlockAchievement(masterCheckDTO);
        }
    }

    private void updateLearningStreak(Long userId) {
        LocalDate today = LocalDate.now();

        BizLearningStreak streak = streakMapper.selectByUserId(userId);

        if (streak == null) {
            streak = new BizLearningStreak();
            streak.setUserId(userId);
            streak.setCurrentStreak(1);
            streak.setLongestStreak(1);
            streak.setLastStudyDate(today);
            streak.setTotalDays(1);
            streakMapper.insert(streak);
        } else {
            if (streak.getLastStudyDate() == null) {
                streak.setCurrentStreak(1);
                streak.setTotalDays(streak.getTotalDays() + 1);
            } else if (streak.getLastStudyDate().equals(today)) {
                // 今天已记录，不重复
                return;
            } else if (streak.getLastStudyDate().equals(today.minusDays(1))) {
                // 连续
                streak.setCurrentStreak(streak.getCurrentStreak() + 1);
                streak.setTotalDays(streak.getTotalDays() + 1);
            } else {
                // 断了
                streak.setCurrentStreak(1);
                streak.setTotalDays(streak.getTotalDays() + 1);
            }

            if (streak.getCurrentStreak() > streak.getLongestStreak()) {
                streak.setLongestStreak(streak.getCurrentStreak());
            }
            streak.setLastStudyDate(today);
            streakMapper.updateById(streak);
        }
    }
}
