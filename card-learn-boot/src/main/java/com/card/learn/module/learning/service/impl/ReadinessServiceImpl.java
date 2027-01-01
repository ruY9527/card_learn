package com.card.learn.module.learning.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.card.learn.common.constant.ExamAttemptStatus;
import com.card.learn.common.constant.MilestoneStatus;
import com.card.learn.common.constant.RoadmapStatus;
import com.card.learn.common.exception.BusinessException;
import com.card.learn.module.content.model.entity.BizCard;
import com.card.learn.module.content.service.IBizCardService;
import com.card.learn.module.learning.algorithm.ExamReadinessCalculator;
import com.card.learn.module.learning.algorithm.ExamReadinessCalculator.ReadinessInputs;
import com.card.learn.module.learning.algorithm.ExamReadinessCalculator.ReadinessResult;
import com.card.learn.module.learning.algorithm.FsrsAlgorithm;
import com.card.learn.module.learning.mapper.BizExamAttemptMapper;
import com.card.learn.module.learning.mapper.BizFocusSessionMapper;
import com.card.learn.module.learning.mapper.BizRoadmapMilestoneMapper;
import com.card.learn.module.learning.mapper.BizStudyHistoryMapper;
import com.card.learn.module.learning.mapper.BizStudyRoadmapMapper;
import com.card.learn.module.learning.mapper.BizUserProgressMapper;
import com.card.learn.module.learning.model.entity.BizExamAttempt;
import com.card.learn.module.learning.model.entity.BizFocusSession;
import com.card.learn.module.learning.model.entity.BizRoadmapMilestone;
import com.card.learn.module.learning.model.entity.BizStudyHistory;
import com.card.learn.module.learning.model.entity.BizStudyRoadmap;
import com.card.learn.module.learning.model.entity.BizUserProgress;
import com.card.learn.module.learning.service.IReadinessService;
import com.card.learn.module.question.model.vo.QuestionPeriodMetricsVO;
import com.card.learn.module.question.service.IQuestionBankService;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 备考就绪度与阶段战报实现（v2.9，纯读取聚合 + 纯计算组件）
 */
@Service
@RequiredArgsConstructor
public class ReadinessServiceImpl implements IReadinessService {

    private final BizUserProgressMapper progressMapper;
    private final BizStudyRoadmapMapper roadmapMapper;
    private final BizRoadmapMilestoneMapper milestoneMapper;
    private final BizExamAttemptMapper attemptMapper;
    private final BizFocusSessionMapper focusMapper;
    private final BizStudyHistoryMapper historyMapper;
    private final IBizCardService cardService;

    private IQuestionBankService questionBankService;

    @Autowired(required = false)
    public void setQuestionBankService(IQuestionBankService questionBankService) {
        this.questionBankService = questionBankService;
    }

    @Override
    public ReadinessResult getReadiness(Long userId) {
        requireUser(userId);
        ReadinessInputs inputs = new ReadinessInputs();
        inputs.setFsrsRetentionScore(fsrsRetentionScore(userId));
        inputs.setRoadmapOnScheduleScore(roadmapScore(userId));
        inputs.setExamTrendScore(examTrendScore(userId));
        inputs.setFocusConsistencyScore(focusConsistencyScore(userId));
        return ExamReadinessCalculator.calculate(inputs);
    }

    @Override
    public Map<String, Object> getMilestoneCard(Long userId, String range) {
        requireUser(userId);
        String normalized = range == null || range.trim().isEmpty() ? "30d" : range.trim().toLowerCase();
        int days;
        if ("100d".equals(normalized)) {
            days = 100;
        } else if ("year".equals(normalized)) {
            days = 365;
        } else {
            normalized = "30d";
            days = 30;
        }
        LocalDateTime start = LocalDate.now().minusDays(days - 1L).atStartOfDay();
        List<BizStudyHistory> histories = historyMapper.selectList(
                new LambdaQueryWrapper<BizStudyHistory>().eq(BizStudyHistory::getUserId, userId)
                        .ge(BizStudyHistory::getCreateTime, start));
        List<BizFocusSession> focusSessions = focusMapper.selectList(
                new LambdaQueryWrapper<BizFocusSession>().eq(BizFocusSession::getUserId, userId)
                        .ge(BizFocusSession::getStartedAt, start));

        Set<LocalDate> studyDays = new HashSet<LocalDate>();
        int[] hourBuckets = new int[24];
        for (BizStudyHistory h : histories) {
            if (h.getCreateTime() == null) continue;
            studyDays.add(h.getCreateTime().toLocalDate());
            hourBuckets[h.getCreateTime().getHour()]++;
        }
        for (BizFocusSession s : focusSessions) {
            if (s.getStartedAt() != null) studyDays.add(s.getStartedAt().toLocalDate());
        }
        int maxStreak = maxStreak(studyDays);
        int focusMinutes = 0;
        for (BizFocusSession s : focusSessions) {
            focusMinutes += s.getActualMinutes() == null ? 0 : s.getActualMinutes();
        }
        int masteredCount = Math.toIntExact(progressMapper.selectCount(
                new LambdaQueryWrapper<BizUserProgress>().eq(BizUserProgress::getUserId, userId)
                        .eq(BizUserProgress::getStatus, 2)));

        int peakHour = 0;
        for (int i = 1; i < 24; i++) {
            if (hourBuckets[i] > hourBuckets[peakHour]) peakHour = i;
        }
        String subjectTitle = mainSubjectTitle(userId);
        int beatPercentile = Math.min(99, 45 + studyDays.size() * 2 + masteredCount / 20);

        Map<String, Object> card = new HashMap<String, Object>();
        card.put("range", normalized);
        card.put("studyDays", studyDays.size());
        card.put("maxStreak", maxStreak);
        card.put("masteredCount", masteredCount);
        card.put("totalFocusHours", Math.round(focusMinutes / 6.0) / 10.0);
        card.put("peakHour", String.format("%02d:00-%02d:00", peakHour, (peakHour + 1) % 24));
        card.put("subjectTitle", subjectTitle);
        card.put("beatPercentile", beatPercentile);
        card.put("generatedAt", LocalDateTime.now().toString());
        return card;
    }

    private double fsrsRetentionScore(Long userId) {
        List<BizUserProgress> progresses = progressMapper.selectList(
                new LambdaQueryWrapper<BizUserProgress>().eq(BizUserProgress::getUserId, userId));
        if (progresses.isEmpty()) {
            return 0.0;
        }
        double sumR = 0.0;
        int fsrsCount = 0;
        int mastered = 0;
        for (BizUserProgress p : progresses) {
            if (Integer.valueOf(2).equals(p.getStatus())) mastered++;
            Double s = p.getFsrsStability();
            if (s != null && s > 0) {
                double elapsed = p.getLastReviewTime() == null ? 0.0
                        : Math.max(0.0, ChronoUnit.DAYS.between(p.getLastReviewTime(), LocalDateTime.now()));
                sumR += FsrsAlgorithm.retrievability(elapsed, s) * 100.0;
                fsrsCount++;
            }
        }
        if (fsrsCount > 0) {
            return sumR / fsrsCount;
        }
        return mastered * 100.0 / progresses.size();
    }

    private double roadmapScore(Long userId) {
        BizStudyRoadmap active = roadmapMapper.selectOne(
                new LambdaQueryWrapper<BizStudyRoadmap>().eq(BizStudyRoadmap::getUserId, userId)
                        .eq(BizStudyRoadmap::getStatus, RoadmapStatus.ACTIVE.getCode()));
        if (active == null) {
            return 0.0;
        }
        List<BizRoadmapMilestone> milestones = milestoneMapper.selectList(
                new LambdaQueryWrapper<BizRoadmapMilestone>().eq(BizRoadmapMilestone::getRoadmapId, active.getRoadmapId()));
        if (milestones.isEmpty()) {
            return 0.0;
        }
        int onTrack = 0;
        for (BizRoadmapMilestone m : milestones) {
            String status = m.getStatus();
            if (MilestoneStatus.COMPLETED.getCode().equals(status)
                    || MilestoneStatus.ON_TRACK.getCode().equals(status)
                    || (m.getTargetCards() != null && m.getTargetCards() > 0
                        && m.getCompletedCards() != null && m.getCompletedCards() >= m.getTargetCards())) {
                onTrack++;
            }
        }
        return onTrack * 100.0 / milestones.size();
    }

    private double examTrendScore(Long userId) {
        List<BizExamAttempt> attempts = attemptMapper.selectList(
                new LambdaQueryWrapper<BizExamAttempt>().eq(BizExamAttempt::getUserId, userId)
                        .eq(BizExamAttempt::getStatus, ExamAttemptStatus.SUBMITTED.getCode())
                        .orderByDesc(BizExamAttempt::getSubmittedAt));
        double examScore = 0.0;
        int count = 0;
        for (BizExamAttempt a : attempts) {
            if (a.getTotalScore() == null || a.getTotalScore().compareTo(java.math.BigDecimal.ZERO) <= 0) {
                continue;
            }
            double rate = a.getObtainedScore() == null ? 0.0
                    : a.getObtainedScore().multiply(java.math.BigDecimal.valueOf(100.0))
                            .divide(a.getTotalScore(), 2, java.math.RoundingMode.HALF_UP).doubleValue();
            examScore += Math.max(0.0, Math.min(100.0, rate));
            count++;
        }
        double paperAvg = count == 0 ? -1.0 : (examScore / count);
        double qBankAvg = -1.0;
        if (questionBankService != null) {
            QuestionPeriodMetricsVO qMetrics = questionBankService.getPeriodMetrics(
                    userId, LocalDate.now().minusDays(30).atStartOfDay(), LocalDateTime.now());
            if (qMetrics != null && qMetrics.getAttemptCount() != null && qMetrics.getAttemptCount() > 0) {
                qBankAvg = qMetrics.getAccuracyRate() == null ? 0.0 : qMetrics.getAccuracyRate().doubleValue();
            }
        }
        if (paperAvg >= 0.0 && qBankAvg >= 0.0) {
            return paperAvg * 0.6 + qBankAvg * 0.4;
        }
        if (paperAvg >= 0.0) {
            return paperAvg;
        }
        return qBankAvg >= 0.0 ? qBankAvg : 0.0;
    }

    private double focusConsistencyScore(Long userId) {
        LocalDateTime start = LocalDate.now().minusDays(6).atStartOfDay();
        List<BizFocusSession> sessions = focusMapper.selectList(
                new LambdaQueryWrapper<BizFocusSession>().eq(BizFocusSession::getUserId, userId)
                        .ge(BizFocusSession::getStartedAt, start));
        Set<LocalDate> days = new HashSet<LocalDate>();
        for (BizFocusSession s : sessions) {
            if (s.getStartedAt() != null) days.add(s.getStartedAt().toLocalDate());
        }
        return days.size() * 100.0 / 7.0;
    }

    private int maxStreak(Set<LocalDate> days) {
        List<LocalDate> sorted = new ArrayList<LocalDate>(days);
        sorted.sort(Comparator.naturalOrder());
        int best = 0;
        int current = 0;
        LocalDate prev = null;
        for (LocalDate day : sorted) {
            if (prev != null && ChronoUnit.DAYS.between(prev, day) == 1) {
                current++;
            } else {
                current = 1;
            }
            best = Math.max(best, current);
            prev = day;
        }
        return best;
    }

    private String mainSubjectTitle(Long userId) {
        List<BizUserProgress> progresses = progressMapper.selectList(
                new LambdaQueryWrapper<BizUserProgress>().eq(BizUserProgress::getUserId, userId));
        Map<Long, Integer> counts = new HashMap<Long, Integer>();
        for (BizUserProgress p : progresses) {
            BizCard card = cardService.getById(p.getCardId());
            if (card == null || card.getSubjectId() == null) continue;
            Long sid = card.getSubjectId();
            counts.put(sid, counts.containsKey(sid) ? counts.get(sid) + 1 : 1);
        }
        Long top = null;
        int max = 0;
        for (Map.Entry<Long, Integer> e : counts.entrySet()) {
            if (e.getValue() > max) {
                max = e.getValue();
                top = e.getKey();
            }
        }
        if (top == null) {
            return "全科蓄力型";
        }
        return "科目#" + top + " 主力攻坚";
    }

    private void requireUser(Long userId) {
        if (userId == null) {
            throw new BusinessException("请先登录");
        }
    }
}
