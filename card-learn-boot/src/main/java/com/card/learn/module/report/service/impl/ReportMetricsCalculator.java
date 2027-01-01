package com.card.learn.module.report.service.impl;

import com.card.learn.common.constant.AppConstants;
import com.card.learn.common.constant.AppMessages;
import com.card.learn.module.report.model.entity.BizDailyStatsSnapshot;
import com.card.learn.module.learning.model.entity.BizStudyHistory;
import com.card.learn.module.report.mapper.BizDailyStatsSnapshotMapper;
import com.card.learn.module.learning.service.IBizStudyHistoryService;
import com.card.learn.module.learning.service.IBizUserProgressService;
import com.card.learn.module.learning.service.IWeakPointService;
import com.card.learn.module.question.model.vo.QuestionPeriodMetricsVO;
import com.card.learn.module.question.service.IQuestionBankService;
import com.card.learn.module.report.model.vo.ComparisonVO;
import com.card.learn.module.report.model.vo.LearningHabitsVO;
import com.card.learn.module.report.model.vo.MasteryTrendVO;
import com.card.learn.module.report.model.vo.ReportDetailVO;
import com.card.learn.module.report.model.vo.ReportOverviewVO;
import com.card.learn.module.report.model.vo.SubjectAnalysisVO;
import com.card.learn.module.learning.model.vo.SubjectLearnStatsVO;
import com.card.learn.module.report.model.vo.SuggestionVO;
import com.card.learn.module.report.model.vo.TrendPointVO;
import com.card.learn.module.learning.model.vo.WeakPointVO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.math.RoundingMode;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 学习报告指标计算器
 * <p>
 * 只负责把原始学习数据聚合成报告各区块指标，不承担报告持久化与周期计算职责。
 * </p>
 */
@Component
@RequiredArgsConstructor
public class ReportMetricsCalculator {

    /** 掌握状态：已掌握 */
    private static final int STATUS_MASTERED = com.card.learn.common.constant.StudyStatus.MASTERED.getCode();

    /** 掌握状态：已遗忘 */
    private static final int STATUS_FORGOTTEN = 0;

    /** 薄弱点默认取前 N 条 */
    private static final int WEAK_POINT_LIMIT = 10;

    /** 掌握率低阈值 */
    private static final int MASTERY_RATE_LOW = 40;

    /** 掌握率中阈值 */
    private static final int MASTERY_RATE_MEDIUM = 60;

    /** 学习频率高阈值 */
    private static final int STUDY_FREQUENCY_HIGH = 5;

    /** 学习频率低阈值 */
    private static final int STUDY_FREQUENCY_LOW = 3;

    /** 上午起始小时 */
    private static final int MORNING_START_HOUR = 6;

    /** 上午结束小时 */
    private static final int MORNING_END_HOUR = 12;

    /** 下午结束小时 */
    private static final int AFTERNOON_END_HOUR = 18;

    /** 高峰时段跨度（小时） */
    private static final int PEAK_HOUR_SPAN = 2;

    /** 一天小时数 */
    private static final int HOURS_PER_DAY = 24;

    /** 一周天数 */
    private static final int DAYS_PER_WEEK = 7;

    private final IBizUserProgressService progressService;

    private final IBizStudyHistoryService studyHistoryService;

    private final IWeakPointService weakPointService;

    private final BizDailyStatsSnapshotMapper dailyStatsMapper;

    private IQuestionBankService questionBankService;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    public void setQuestionBankService(IQuestionBankService questionBankService) {
        this.questionBankService = questionBankService;
    }

    /**
     * 构建报告概览
     */
    public ReportOverviewVO buildOverview(Long userId, LocalDate startDate, LocalDate endDate) {
        ReportOverviewVO overview = new ReportOverviewVO();
        LocalDateTime start = startDate.atStartOfDay();
        LocalDateTime end = endDate.atTime(LocalTime.MAX);

        Long totalCards = progressService.countByCondition(userId, null, null, start, end);
        overview.setTotalCards(totalCards != null ? totalCards.intValue() : 0);

        Long newMastered = progressService.countByCondition(userId, STATUS_MASTERED, STATUS_MASTERED, start, end);
        overview.setNewMastered(newMastered != null ? newMastered.intValue() : 0);

        Long forgotten = progressService.countByCondition(userId, STATUS_FORGOTTEN, STATUS_FORGOTTEN, start, end);
        overview.setForgotten(forgotten != null ? forgotten.intValue() : 0);

        overview.setStreakDays(calculateStreakDays(userId));
        int questionAttempts = 0;
        int questionAccuracy = 0;
        if (questionBankService != null) {
            QuestionPeriodMetricsVO qMetrics = questionBankService.getPeriodMetrics(userId, start, end);
            if (qMetrics != null) {
                questionAttempts = qMetrics.getAttemptCount() == null ? 0 : qMetrics.getAttemptCount();
                questionAccuracy = qMetrics.getAccuracyRate() == null ? 0 : qMetrics.getAccuracyRate();
            }
        }
        overview.setQuestionAttempts(questionAttempts);
        overview.setQuestionAccuracy(questionAccuracy);
        overview.setStudyDuration(overview.getTotalCards() * AppConstants.MINUTES_PER_CARD + questionAttempts * 2);

        // 环比上一等长周期
        long periodDays = java.time.temporal.ChronoUnit.DAYS.between(startDate, endDate) + 1;
        LocalDate prevEnd = startDate.minusDays(1);
        LocalDate prevStart = prevEnd.minusDays(Math.max(0L, periodDays - 1));
        LocalDateTime pStart = prevStart.atStartOfDay();
        LocalDateTime pEnd = prevEnd.atTime(LocalTime.MAX);
        Long prevTotal = progressService.countByCondition(userId, null, null, pStart, pEnd);
        Long prevMastered = progressService.countByCondition(userId, STATUS_MASTERED, STATUS_MASTERED, pStart, pEnd);
        Long prevForgotten = progressService.countByCondition(userId, STATUS_FORGOTTEN, STATUS_FORGOTTEN, pStart, pEnd);
        ComparisonVO cmp = new ComparisonVO();
        cmp.setTotalCardsChange(formatDelta(overview.getTotalCards(), prevTotal == null ? 0 : prevTotal.intValue()));
        cmp.setNewMasteredChange(formatDelta(overview.getNewMastered(), prevMastered == null ? 0 : prevMastered.intValue()));
        cmp.setForgottenChange(formatDelta(overview.getForgotten(), prevForgotten == null ? 0 : prevForgotten.intValue()));
        overview.setComparison(cmp);
        return overview;
    }

    private String formatDelta(int current, int previous) {
        if (previous <= 0) {
            return current > 0 ? ("+" + current) : "0";
        }
        int pct = (int) Math.round((current - previous) * 100.0 / previous);
        return (pct >= 0 ? "+" : "") + pct + "%";
    }

    /**
     * 构建掌握率趋势
     */
    public MasteryTrendVO buildMasteryTrend(Long userId, LocalDate startDate, LocalDate endDate) {
        MasteryTrendVO trend = new MasteryTrendVO();

        // 优先使用每日统计快照：一次查询构建全部趋势，避免逐日循环查询（N+1），
        // 且快照的 stats_date 不会被 progress.update_time 覆盖，历史数据稳定。
        List<BizDailyStatsSnapshot> snapshots = dailyStatsMapper.selectByUserAndDateRange(userId, startDate, endDate);
        Map<LocalDate, Integer> snapshotRateMap = new HashMap<>();
        if (snapshots != null) {
            for (BizDailyStatsSnapshot snap : snapshots) {
                if (snap.getStatsDate() != null) {
                    int rate = snap.getMasteryRate() != null
                            ? snap.getMasteryRate().setScale(0, RoundingMode.HALF_UP).intValue()
                            : 0;
                    snapshotRateMap.put(snap.getStatsDate(), rate);
                }
            }
        }

        // 构建每日趋势数据：有快照用快照，无快照回退到基于 learns 的即时计算
        List<TrendPointVO> trendData = new ArrayList<>();
        LocalDate current = startDate;
        while (!current.isAfter(endDate)) {
            Integer cached = snapshotRateMap.get(current);
            int rate = cached != null ? cached.intValue() : calculateMasteryRate(userId, current);
            trendData.add(new TrendPointVO(current.toString(), rate));
            current = current.plusDays(1);
        }
        trend.setTrendData(trendData);

        // 起止掌握率直接取趋势首尾，保证与趋势数据一致
        int startRate = trendData.isEmpty() ? 0 : trendData.get(0).getRate();
        int endRate = trendData.isEmpty() ? 0 : trendData.get(trendData.size() - 1).getRate();
        trend.setStartRate(startRate);
        trend.setEndRate(endRate);
        trend.setChangeRate(endRate - startRate);
        return trend;
    }

    /**
     * 构建科目分析
     */
    public List<SubjectAnalysisVO> buildSubjectAnalysis(Long userId, LocalDate startDate, LocalDate endDate) {
        List<SubjectLearnStatsVO> stats = progressService.getSubjectStats(userId);
        List<SubjectAnalysisVO> result = new ArrayList<>();
        if (stats == null) {
            return result;
        }

        for (SubjectLearnStatsVO stat : stats) {
            SubjectAnalysisVO analysis = new SubjectAnalysisVO();
            analysis.setSubjectId(stat.getSubjectId() != null ? stat.getSubjectId().longValue() : null);
            analysis.setSubjectName(stat.getSubjectName());
            analysis.setMajorName(stat.getMajorName());
            int total = stat.getTotalCards() != null ? stat.getTotalCards().intValue() : 0;
            int mastered = stat.getMasteredCount() != null ? stat.getMasteredCount().intValue() : 0;
            int fuzzy = stat.getFuzzyCount() != null ? stat.getFuzzyCount().intValue() : 0;
            int studied = mastered + fuzzy;
            analysis.setTotalCards(total);
            analysis.setMastered(mastered);
            analysis.setFuzzy(fuzzy);
            analysis.setStudied(studied);
            analysis.setWeakPoints(0);

            analysis.setMasteryRate(total > 0 ? mastered * 100 / total : 0);
            analysis.setLearnedMasteryRate(studied > 0 ? mastered * 100 / studied : 0);
            result.add(analysis);
        }
        // 已开始学习的科目优先排在前面，按已学数与已掌握数降序
        Collections.sort(result, new Comparator<SubjectAnalysisVO>() {
            @Override
            public int compare(SubjectAnalysisVO a, SubjectAnalysisVO b) {
                int sa = a.getStudied() == null ? 0 : a.getStudied();
                int sb = b.getStudied() == null ? 0 : b.getStudied();
                int cmp = Integer.compare(sb, sa);
                if (cmp != 0) {
                    return cmp;
                }
                int ma = a.getMastered() == null ? 0 : a.getMastered();
                int mb = b.getMastered() == null ? 0 : b.getMastered();
                return Integer.compare(mb, ma);
            }
        });
        return result;
    }

    /**
     * 构建学习习惯分析
     */
    public LearningHabitsVO buildLearningHabits(Long userId, LocalDate startDate, LocalDate endDate) {
        LearningHabitsVO habits = new LearningHabitsVO();

        List<BizStudyHistory> history = studyHistoryService.listByUserAndDateRange(
                userId, startDate.atStartOfDay(), endDate.atTime(LocalTime.MAX));

        if (history == null || history.isEmpty()) {
            habits.setMorning(0);
            habits.setAfternoon(0);
            habits.setEvening(0);
            habits.setPeakHour(AppMessages.NO_DATA);
            habits.setMostActiveDay(AppMessages.NO_DATA);
            habits.setAvgDailyDuration(0);
            habits.setStudyFrequency(0);
            return habits;
        }

        int morning = 0;
        int afternoon = 0;
        int evening = 0;
        Map<Integer, Integer> hourCounts = new HashMap<>();
        Map<DayOfWeek, Integer> dayCounts = new HashMap<>();

        for (BizStudyHistory h : history) {
            LocalDateTime time = h.getCreateTime();
            if (time == null) {
                continue;
            }
            int hour = time.getHour();
            if (hour >= MORNING_START_HOUR && hour < MORNING_END_HOUR) {
                morning++;
            } else if (hour >= MORNING_END_HOUR && hour < AFTERNOON_END_HOUR) {
                afternoon++;
            } else {
                evening++;
            }
            hourCounts.merge(hour, 1, Integer::sum);
            dayCounts.merge(time.getDayOfWeek(), 1, Integer::sum);
        }

        int total = history.size();
        habits.setMorning(morning * 100 / total);
        habits.setAfternoon(afternoon * 100 / total);
        habits.setEvening(evening * 100 / total);

        int peakHour = resolvePeakHour(hourCounts);
        habits.setPeakHour(String.format("%02d:00-%02d:00", peakHour, (peakHour + PEAK_HOUR_SPAN) % HOURS_PER_DAY));
        habits.setMostActiveDay(formatDayOfWeek(resolveActiveDay(dayCounts)));

        long daysBetween = java.time.temporal.ChronoUnit.DAYS.between(startDate, endDate) + 1;
        habits.setAvgDailyDuration(daysBetween > 0
                ? (int) (total * (double) AppConstants.MINUTES_PER_CARD / daysBetween)
                : 0);

        long studyDays = history.stream()
                .filter(h -> h.getCreateTime() != null)
                .map(h -> h.getCreateTime().toLocalDate())
                .distinct()
                .count();
        habits.setStudyFrequency((int) (studyDays * DAYS_PER_WEEK / Math.max(daysBetween, 1)));
        return habits;
    }

    /**
     * 构建薄弱点列表
     */
    public List<WeakPointVO> buildWeakPoints(Long userId) {
        return weakPointService.listWeakPoints(userId, 0, WEAK_POINT_LIMIT);
    }

    /**
     * 构建改进建议
     */
    public List<SuggestionVO> buildSuggestions(ReportDetailVO detail) {
        List<SuggestionVO> suggestions = new ArrayList<>();

        // 仅对“已开始学习”的科目生成掌握率建议，避免未学跨专业科目 0% 刷屏告警，最多取 Top 3
        if (detail.getSubjectAnalysis() != null) {
            List<SubjectAnalysisVO> startedSubjects = new ArrayList<SubjectAnalysisVO>();
            for (SubjectAnalysisVO subject : detail.getSubjectAnalysis()) {
                int studied = subject.getStudied() == null ? 0 : subject.getStudied();
                if (studied > 0) {
                    startedSubjects.add(subject);
                }
            }
            Collections.sort(startedSubjects, new Comparator<SubjectAnalysisVO>() {
                @Override
                public int compare(SubjectAnalysisVO a, SubjectAnalysisVO b) {
                    int ra = a.getLearnedMasteryRate() != null ? a.getLearnedMasteryRate() : 0;
                    int rb = b.getLearnedMasteryRate() != null ? b.getLearnedMasteryRate() : 0;
                    return Integer.compare(ra, rb);
                }
            });
            int subjectSuggestionCount = 0;
            for (SubjectAnalysisVO subject : startedSubjects) {
                if (subjectSuggestionCount >= 3) {
                    break;
                }
                int rate = subject.getLearnedMasteryRate() != null ? subject.getLearnedMasteryRate()
                        : (subject.getMasteryRate() == null ? 0 : subject.getMasteryRate());
                if (rate < MASTERY_RATE_LOW) {
                    suggestions.add(new SuggestionVO(AppConstants.SUGGESTION_TYPE_SUBJECT,
                            AppConstants.PRIORITY_HIGH,
                            subject.getSubjectName() + "已学卡片掌握率偏低(" + rate + "%)，建议优先巩固模糊/错题卡片"));
                    subjectSuggestionCount++;
                } else if (rate < MASTERY_RATE_MEDIUM) {
                    suggestions.add(new SuggestionVO(AppConstants.SUGGESTION_TYPE_SUBJECT,
                            AppConstants.PRIORITY_MEDIUM,
                            subject.getSubjectName() + "已学卡片掌握率(" + rate + "%)有提升空间，建议结合间隔复习巩固"));
                    subjectSuggestionCount++;
                }
            }
            if (startedSubjects.isEmpty()) {
                suggestions.add(new SuggestionVO(AppConstants.SUGGESTION_TYPE_SUBJECT,
                        AppConstants.PRIORITY_LOW,
                        "当前尚未有已学科目记录，建议先选择目标科目并开启每日刷卡计划"));
            }
        }

        if (detail.getWeakPoints() != null && !detail.getWeakPoints().isEmpty()) {
            WeakPointVO topWeak = detail.getWeakPoints().get(0);
            suggestions.add(new SuggestionVO(AppConstants.SUGGESTION_TYPE_CARD, AppConstants.PRIORITY_HIGH,
                    String.format(AppMessages.SUGGESTION_WEAK_CARD,
                            topWeak.getFrontContent(), topWeak.getErrorCount())));
        }

        LearningHabitsVO habits = detail.getLearningHabits();
        if (habits != null && habits.getStudyFrequency() != null) {
            if (habits.getStudyFrequency() >= STUDY_FREQUENCY_HIGH) {
                suggestions.add(new SuggestionVO(AppConstants.SUGGESTION_TYPE_HABIT,
                        AppConstants.PRIORITY_MEDIUM, AppMessages.SUGGESTION_KEEP_RHYTHM));
            } else if (habits.getStudyFrequency() < STUDY_FREQUENCY_LOW) {
                suggestions.add(new SuggestionVO(AppConstants.SUGGESTION_TYPE_HABIT,
                        AppConstants.PRIORITY_HIGH, AppMessages.SUGGESTION_LOW_FREQUENCY));
            }
        }

        if (suggestions.isEmpty()) {
            suggestions.add(new SuggestionVO(AppConstants.SUGGESTION_TYPE_HABIT,
                    AppConstants.PRIORITY_LOW, AppMessages.SUGGESTION_KEEP_HABIT));
        }
        return suggestions;
    }

    /**
     * 计算指定日期的掌握率
     */
    public int calculateMasteryRate(Long userId, LocalDate date) {
        LocalDateTime end = date.atTime(LocalTime.MAX);
        Long total = progressService.countByCondition(userId, null, null, null, end);
        if (total == null || total == 0) {
            return 0;
        }
        Long mastered = progressService.countByCondition(userId, STATUS_MASTERED, STATUS_MASTERED, null, end);
        long masteredValue = mastered != null ? mastered : 0L;
        return (int) (masteredValue * 100 / total);
    }

    /**
     * 计算连续学习天数
     */
    public int calculateStreakDays(Long userId) {
        int streak = 0;
        LocalDate checkDate = LocalDate.now();
        while (true) {
            Long count = progressService.countByCondition(userId, null, null,
                    checkDate.atStartOfDay(), checkDate.atTime(LocalTime.MAX));
            if (count == null || count <= 0) {
                break;
            }
            streak++;
            checkDate = checkDate.minusDays(1);
        }
        return streak;
    }

    private int resolvePeakHour(Map<Integer, Integer> hourCounts) {
        if (hourCounts.isEmpty()) {
            return MORNING_START_HOUR + PEAK_HOUR_SPAN;
        }
        int peakHour = MORNING_START_HOUR + PEAK_HOUR_SPAN;
        int peakCount = -1;
        for (Map.Entry<Integer, Integer> entry : hourCounts.entrySet()) {
            if (entry.getValue() != null && entry.getValue() > peakCount) {
                peakCount = entry.getValue();
                peakHour = entry.getKey();
            }
        }
        return peakHour;
    }

    private DayOfWeek resolveActiveDay(Map<DayOfWeek, Integer> dayCounts) {
        DayOfWeek activeDay = DayOfWeek.MONDAY;
        int activeCount = -1;
        for (Map.Entry<DayOfWeek, Integer> entry : dayCounts.entrySet()) {
            if (entry.getValue() != null && entry.getValue() > activeCount) {
                activeCount = entry.getValue();
                activeDay = entry.getKey();
            }
        }
        return activeDay;
    }

    /**
     * 格式化星期
     */
    private String formatDayOfWeek(DayOfWeek dow) {
        if (dow == null) {
            return "";
        }
        switch (dow) {
            case MONDAY:
                return AppMessages.DAY_MONDAY;
            case TUESDAY:
                return AppMessages.DAY_TUESDAY;
            case WEDNESDAY:
                return AppMessages.DAY_WEDNESDAY;
            case THURSDAY:
                return AppMessages.DAY_THURSDAY;
            case FRIDAY:
                return AppMessages.DAY_FRIDAY;
            case SATURDAY:
                return AppMessages.DAY_SATURDAY;
            case SUNDAY:
                return AppMessages.DAY_SUNDAY;
            default:
                return "";
        }
    }
}
