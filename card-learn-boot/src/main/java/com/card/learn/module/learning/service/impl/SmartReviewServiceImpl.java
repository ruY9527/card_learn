package com.card.learn.module.learning.service.impl;

import com.card.learn.common.constant.AppMessages;
import com.card.learn.common.exception.BusinessException;
import com.card.learn.module.learning.algorithm.SmartReviewPriorityCalculator;
import com.card.learn.module.learning.algorithm.SmartReviewRebalancePlanner;
import com.card.learn.module.learning.mapper.BizReviewPlanMapper;
import com.card.learn.module.learning.mapper.BizUserLearningProfileMapper;
import com.card.learn.module.learning.mapper.SmartReviewMapper;
import com.card.learn.module.learning.model.dto.SmartReviewProfileUpdateDTO;
import com.card.learn.module.learning.model.dto.SmartReviewRebalanceDTO;
import com.card.learn.module.learning.model.entity.BizUserLearningProfile;
import com.card.learn.module.learning.model.vo.DailyLoadVO;
import com.card.learn.module.learning.model.vo.LearningProfileVO;
import com.card.learn.module.learning.model.vo.SmartReviewCardVO;
import com.card.learn.module.learning.model.vo.SmartReviewQueueVO;
import com.card.learn.module.learning.service.SmartReviewService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

/**
 * 智能复习服务实现：四维优先级队列、一键顺延分散（Load Balancer）与学习画像。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SmartReviewServiceImpl implements SmartReviewService {

    private static final int DEFAULT_SPREAD_DAYS = 5;
    private static final int MIN_SPREAD_DAYS = 3;
    private static final int MAX_SPREAD_DAYS = 7;

    private static final int CAP_MIN = 10;
    private static final int CAP_MAX = 200;
    private static final int HOUR_MIN = 0;
    private static final int HOUR_MAX = 23;
    private static final int SWITCH_OFF = 0;
    private static final int SWITCH_ON = 1;

    private final SmartReviewMapper smartReviewMapper;

    private final BizUserLearningProfileMapper profileMapper;

    private final BizReviewPlanMapper reviewPlanMapper;

    private final SmartReviewProfileSupport profileSupport;

    @Override
    public SmartReviewQueueVO getQueue(Long userId) {
        BizUserLearningProfile profile = profileSupport.getOrInitProfile(userId);
        int dailyCap = profileSupport.resolveDailyCap(profile);

        LocalDate today = LocalDate.now();
        LocalDateTime endTime = today.plusDays(1).atStartOfDay();
        List<SmartReviewCardVO> dueCards = smartReviewMapper.selectDueCardsForQueue(userId, endTime);
        if (dueCards == null) {
            dueCards = new ArrayList<>();
        }

        Integer daysToExam = profileSupport.resolveDaysToExam();
        LocalDateTime now = LocalDateTime.now();
        for (SmartReviewCardVO card : dueCards) {
            applyPriority(card, daysToExam, now);
        }
        sortByPriority(dueCards);

        int totalDueCount = dueCards.size();
        int recommendedCount = Math.min(dailyCap, totalDueCount);
        List<SmartReviewCardVO> recommended = new ArrayList<>(dueCards.subList(0, recommendedCount));

        SmartReviewQueueVO vo = new SmartReviewQueueVO();
        vo.setTotalDueCount(Integer.valueOf(totalDueCount));
        vo.setDailyCap(Integer.valueOf(dailyCap));
        vo.setOverloadCount(Integer.valueOf(Math.max(0, totalDueCount - dailyCap)));
        vo.setRecommendedCards(recommended);
        return vo;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public List<DailyLoadVO> rebalance(Long userId, SmartReviewRebalanceDTO dto) {
        int spreadDays = normalizeSpreadDays(dto == null ? null : dto.getSpreadDays());
        BizUserLearningProfile profile = profileSupport.getOrInitProfile(userId);
        int dailyCap = profileSupport.resolveDailyCap(profile);

        LocalDate today = LocalDate.now();
        LocalDateTime endTime = today.plusDays(1).atStartOfDay();
        List<SmartReviewCardVO> dueCards = smartReviewMapper.selectDueCardsForQueue(userId, endTime);
        if (dueCards == null) {
            dueCards = new ArrayList<>();
        }

        Integer daysToExam = profileSupport.resolveDaysToExam();
        LocalDateTime now = LocalDateTime.now();
        List<SmartReviewRebalancePlanner.CardPriority> priorities = new ArrayList<>();
        for (SmartReviewCardVO card : dueCards) {
            applyPriority(card, daysToExam, now);
            priorities.add(new SmartReviewRebalancePlanner.CardPriority(card.getCardId(), card.getPriorityScore()));
        }

        SmartReviewRebalancePlanner.RebalancePlan plan =
                SmartReviewRebalancePlanner.plan(priorities, dailyCap, spreadDays, today);

        for (Map.Entry<Long, Integer> entry : plan.getMoveDayOffsets().entrySet()) {
            LocalDate targetDate = today.plusDays(entry.getValue().longValue());
            smartReviewMapper.updateNextReviewTime(userId, entry.getKey(), targetDate.atStartOfDay());
            reviewPlanMapper.updateScheduledDateByUserAndCard(userId, entry.getKey(), targetDate);
        }

        log.info("智能复习顺延分散完成 userId={} 到期数={} 上限={} 分散天数={} 顺延张数={}",
                userId, dueCards.size(), dailyCap, spreadDays, plan.getMoveDayOffsets().size());
        return plan.getDailyLoads();
    }

    @Override
    public LearningProfileVO getProfile(Long userId) {
        return profileSupport.toVO(profileSupport.getOrInitProfile(userId));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public LearningProfileVO updateProfile(Long userId, SmartReviewProfileUpdateDTO dto) {
        BizUserLearningProfile profile = profileSupport.getOrInitProfile(userId);
        if (dto != null) {
            applyProfileUpdates(profile, dto);
            profile.setUpdateTime(LocalDateTime.now());
            profileMapper.updateById(profile);
        }
        return profileSupport.toVO(profile);
    }

    @Override
    public BizUserLearningProfile getOrInitProfile(Long userId) {
        return profileSupport.getOrInitProfile(userId);
    }

    @Override
    public int resolveDailyCap(Long userId) {
        return profileSupport.resolveDailyCap(profileSupport.getOrInitProfile(userId));
    }

    @Override
    public int countDueToday(Long userId) {
        LocalDateTime endTime = LocalDate.now().plusDays(1).atStartOfDay();
        return smartReviewMapper.countDueByUser(userId, endTime);
    }

    /**
     * 计算并回填卡片四维优先级与风险等级
     */
    private void applyPriority(SmartReviewCardVO card, Integer daysToExam, LocalDateTime now) {
        SmartReviewPriorityCalculator.PriorityInput input = new SmartReviewPriorityCalculator.PriorityInput();
        input.setNextReviewTime(card.getNextReviewTime());
        input.setLastReviewInterval(card.getLastReviewInterval() != null
                ? card.getLastReviewInterval() : card.getIntervalDays());
        input.setFailStreak(card.getFailStreak());
        input.setEaseFactor(card.getEaseFactor());
        input.setActiveWeakPoint(card.getActiveWeakPoint() != null && card.getActiveWeakPoint().intValue() == 1);
        input.setDifficultyLevel(card.getDifficultyLevel());
        input.setDaysToExam(daysToExam);

        SmartReviewPriorityCalculator.PriorityResult result = SmartReviewPriorityCalculator.calculate(input, now);
        card.setPriorityScore(Double.valueOf(result.getPriorityScore()));
        card.setOverdueScore(Double.valueOf(result.getOverdueScore()));
        card.setWeakScore(Double.valueOf(result.getWeakScore()));
        card.setDifficultyScore(Double.valueOf(result.getDifficultyScore()));
        card.setSprintScore(Double.valueOf(result.getSprintScore()));
        card.setOverdueDays(Long.valueOf(result.getOverdueDays()));
        card.setRiskLevel(result.getRiskLevel());
    }

    /**
     * 按优先级降序排序，同分按卡片ID升序保证确定性
     */
    private void sortByPriority(List<SmartReviewCardVO> cards) {
        Collections.sort(cards, new Comparator<SmartReviewCardVO>() {
            @Override
            public int compare(SmartReviewCardVO a, SmartReviewCardVO b) {
                double scoreA = a.getPriorityScore() == null ? 0.0 : a.getPriorityScore().doubleValue();
                double scoreB = b.getPriorityScore() == null ? 0.0 : b.getPriorityScore().doubleValue();
                int cmp = Double.compare(scoreB, scoreA);
                if (cmp != 0) {
                    return cmp;
                }
                Long idA = a.getCardId() == null ? Long.valueOf(Long.MAX_VALUE) : a.getCardId();
                Long idB = b.getCardId() == null ? Long.valueOf(Long.MAX_VALUE) : b.getCardId();
                return idA.compareTo(idB);
            }
        });
    }

    private int normalizeSpreadDays(Integer spreadDays) {
        if (spreadDays == null) {
            return DEFAULT_SPREAD_DAYS;
        }
        int value = spreadDays.intValue();
        if (value < MIN_SPREAD_DAYS || value > MAX_SPREAD_DAYS) {
            throw new BusinessException(AppMessages.SMART_REVIEW_SPREAD_INVALID);
        }
        return value;
    }

    private void applyProfileUpdates(BizUserLearningProfile profile, SmartReviewProfileUpdateDTO dto) {
        if (dto.getDailyReviewCap() != null) {
            int cap = dto.getDailyReviewCap().intValue();
            if (cap < CAP_MIN || cap > CAP_MAX) {
                throw new BusinessException(AppMessages.SMART_REVIEW_CAP_INVALID);
            }
            profile.setDailyReviewCap(Integer.valueOf(cap));
        }
        if (dto.getReminderEnabled() != null) {
            profile.setReminderEnabled(validateSwitch(dto.getReminderEnabled()));
        }
        if (dto.getReminderHour() != null) {
            profile.setReminderHour(validateHour(dto.getReminderHour()));
        }
        if (dto.getQuietHourStart() != null) {
            profile.setQuietHourStart(validateHour(dto.getQuietHourStart()));
        }
        if (dto.getQuietHourEnd() != null) {
            profile.setQuietHourEnd(validateHour(dto.getQuietHourEnd()));
        }
        if (dto.getEmailReminderEnabled() != null) {
            profile.setEmailReminderEnabled(validateSwitch(dto.getEmailReminderEnabled()));
        }
        if (dto.getPushReminderEnabled() != null) {
            profile.setPushReminderEnabled(validateSwitch(dto.getPushReminderEnabled()));
        }
    }

    private Integer validateSwitch(Integer value) {
        int switchValue = value == null ? SWITCH_OFF : value.intValue();
        if (switchValue != SWITCH_OFF && switchValue != SWITCH_ON) {
            throw new BusinessException(AppMessages.SMART_REVIEW_SWITCH_INVALID);
        }
        return Integer.valueOf(switchValue);
    }

    private Integer validateHour(Integer value) {
        int hour = value == null ? HOUR_MIN : value.intValue();
        if (hour < HOUR_MIN || hour > HOUR_MAX) {
            throw new BusinessException(AppMessages.SMART_REVIEW_HOUR_INVALID);
        }
        return Integer.valueOf(hour);
    }
}
