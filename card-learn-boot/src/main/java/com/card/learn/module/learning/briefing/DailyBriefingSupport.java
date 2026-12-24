package com.card.learn.module.learning.briefing;

import com.card.learn.common.util.Preconditions;
import com.card.learn.module.incentive.model.dto.StreakInfoDTO;
import com.card.learn.module.incentive.service.StreakService;
import com.card.learn.module.learning.model.vo.DailyBriefingVO;
import com.card.learn.module.learning.model.vo.RoadmapTodayVO;
import com.card.learn.module.learning.model.vo.WrongWeeklyDigestVO;
import com.card.learn.module.learning.service.IStudyRoadmapService;
import com.card.learn.module.learning.service.IWrongBookService;
import com.card.learn.module.learning.sprint.ExamRiskPredictor;
import com.card.learn.module.learning.sprint.SprintRiskService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * 每日备考晨报数据源聚合支撑组件（v3.3）
 * <p>
 * 复用既有 Service 接口采集今日路线图任务、考前风险报告、近 7 天错题与连续打卡记录，
 * 交由 {@link DailyBriefingBuilder} 纯计算产出晨报 VO；身份统一来自 SecurityUtils。
 */
@Component
@RequiredArgsConstructor
public class DailyBriefingSupport {

    private final IStudyRoadmapService roadmapService;
    private final SprintRiskService sprintRiskService;
    private final IWrongBookService wrongBookService;
    private final StreakService streakService;

    public DailyBriefingVO buildTodayBriefing(Long userId) {
        Preconditions.requireUser(userId);
        LocalDate today = LocalDate.now();

        RoadmapTodayVO todayTasks = roadmapService.getTodayTasks(userId);
        boolean hasActive = todayTasks != null && Boolean.TRUE.equals(todayTasks.getHasActiveRoadmap());
        String roadmapTitle = hasActive ? todayTasks.getRoadmapTitle() : "";
        Long daysToExam = hasActive ? todayTasks.getDaysToExam() : 0L;
        int todayDue = todayTasks == null ? 0
                : (todayTasks.getTodayDueReviewCount() == null ? 0 : todayTasks.getTodayDueReviewCount());
        int todayNew = todayTasks == null || todayTasks.getNewCards() == null
                ? 0 : todayTasks.getNewCards().size();

        int recentWrong = 0;
        WrongWeeklyDigestVO digest = wrongBookService.weeklyDigest(userId);
        if (digest != null) {
            recentWrong = digest.getRecentWrongCount();
        }

        int currentStreak = 0;
        StreakInfoDTO streak = streakService.getStreak(userId);
        if (streak != null) {
            currentStreak = streak.getCurrentStreak() == null ? 0 : streak.getCurrentStreak();
            LocalDate lastStudyDate = streak.getLastStudyDate();
            if (lastStudyDate != null && lastStudyDate.isBefore(today.minusDays(1))) {
                currentStreak = 0;
            }
        }

        List<ExamRiskPredictor.RiskCardItem> riskItems = loadHighRiskItems(userId);
        return DailyBriefingBuilder.build(today, hasActive, roadmapTitle, daysToExam,
                todayDue, todayNew, recentWrong, currentStreak, riskItems);
    }

    @SuppressWarnings("unchecked")
    private List<ExamRiskPredictor.RiskCardItem> loadHighRiskItems(Long userId) {
        Map<String, Object> report = sprintRiskService.buildRiskReport(userId, null, 20);
        if (report == null) {
            return new ArrayList<ExamRiskPredictor.RiskCardItem>();
        }
        Object items = report.get("items");
        if (items instanceof List) {
            return (List<ExamRiskPredictor.RiskCardItem>) items;
        }
        return new ArrayList<ExamRiskPredictor.RiskCardItem>();
    }
}
