package com.card.learn.module.learning.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.card.learn.common.model.Result;
import com.card.learn.module.learning.mapper.BizExamAttemptMapper;
import com.card.learn.module.learning.mapper.BizFocusSessionMapper;
import com.card.learn.module.learning.mapper.BizQuizSessionMapper;
import com.card.learn.module.learning.mapper.BizStudyRoadmapMapper;
import com.card.learn.module.learning.model.entity.BizExamAttempt;
import com.card.learn.module.learning.model.entity.BizFocusSession;
import com.card.learn.module.learning.model.entity.BizQuizSession;
import com.card.learn.module.learning.model.entity.BizStudyRoadmap;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 全站学习功能活跃度监控控制器（v6.8，番茄钟/快测/模考/路线图，/admin/** 仅管理员可访问）
 */
@RestController
@RequestMapping("/admin/learning")
@Api(tags = "全站学习活跃监控（管理端）")
@RequiredArgsConstructor
public class AdminLearningActivityController {

    private static final DateTimeFormatter LABEL_FMT = DateTimeFormatter.ofPattern("MM-dd");

    private final BizFocusSessionMapper focusSessionMapper;
    private final BizQuizSessionMapper quizSessionMapper;
    private final BizExamAttemptMapper examAttemptMapper;
    private final BizStudyRoadmapMapper studyRoadmapMapper;

    @GetMapping("/activity-stats")
    @ApiOperation("聚合全站番茄钟、冲刺快测、真题模考与路线图活跃指标")
    public Result<Map<String, Object>> getActivityStats() {
        LocalDate today = LocalDate.now();
        Map<LocalDate, Map<String, Object>> trendMap = new LinkedHashMap<LocalDate, Map<String, Object>>();
        for (int i = 6; i >= 0; i--) {
            LocalDate day = today.minusDays(i);
            Map<String, Object> point = new LinkedHashMap<String, Object>();
            point.put("date", day.toString());
            point.put("label", day.format(LABEL_FMT));
            point.put("focusMinutes", 0);
            point.put("focusSessions", 0);
            point.put("quizSessions", 0);
            point.put("examAttempts", 0);
            trendMap.put(day, point);
        }

        // 1. 专注番茄钟
        List<BizFocusSession> focusList = focusSessionMapper.selectList(new LambdaQueryWrapper<BizFocusSession>());
        int focusTotal = focusList.size();
        int focusCompleted = 0;
        int focusTotalMinutes = 0;
        int focusTodayMinutes = 0;
        Set<Long> focusUsers = new HashSet<Long>();
        for (BizFocusSession s : focusList) {
            int mins = s.getActualMinutes() == null ? 0 : Math.max(0, s.getActualMinutes());
            focusTotalMinutes += mins;
            if ("COMPLETED".equals(s.getStatus())) {
                focusCompleted++;
            }
            if (s.getUserId() != null) {
                focusUsers.add(s.getUserId());
            }
            if (s.getStartedAt() != null) {
                LocalDate d = s.getStartedAt().toLocalDate();
                if (today.equals(d)) {
                    focusTodayMinutes += mins;
                }
                Map<String, Object> pt = trendMap.get(d);
                if (pt != null) {
                    pt.put("focusMinutes", ((Integer) pt.get("focusMinutes")) + mins);
                    pt.put("focusSessions", ((Integer) pt.get("focusSessions")) + 1);
                }
            }
        }
        Map<String, Object> focusStats = new LinkedHashMap<String, Object>();
        focusStats.put("totalSessions", focusTotal);
        focusStats.put("completedSessions", focusCompleted);
        focusStats.put("totalMinutes", focusTotalMinutes);
        focusStats.put("todayMinutes", focusTodayMinutes);
        focusStats.put("activeUsers", focusUsers.size());
        focusStats.put("completionRate", focusTotal == 0 ? 0 : Math.round(focusCompleted * 100.0 / focusTotal));

        // 2. 考前冲刺快测
        List<BizQuizSession> quizList = quizSessionMapper.selectList(new LambdaQueryWrapper<BizQuizSession>());
        int quizTotal = quizList.size();
        int quizToday = 0;
        double quizScoreSum = 0.0;
        int quizScoredCount = 0;
        for (BizQuizSession q : quizList) {
            if (q.getScore() != null) {
                quizScoreSum += q.getScore().doubleValue();
                quizScoredCount++;
            }
            if (q.getStartTime() != null) {
                LocalDate d = q.getStartTime().toLocalDate();
                if (today.equals(d)) {
                    quizToday++;
                }
                Map<String, Object> pt = trendMap.get(d);
                if (pt != null) {
                    pt.put("quizSessions", ((Integer) pt.get("quizSessions")) + 1);
                }
            }
        }
        Map<String, Object> quizStats = new LinkedHashMap<String, Object>();
        quizStats.put("totalSessions", quizTotal);
        quizStats.put("todaySessions", quizToday);
        quizStats.put("avgScore", quizScoredCount == 0 ? 0.0 : Math.round((quizScoreSum / quizScoredCount) * 10.0) / 10.0);

        // 3. 真题模考
        List<BizExamAttempt> examList = examAttemptMapper.selectList(new LambdaQueryWrapper<BizExamAttempt>());
        int examTotal = examList.size();
        int examSubmitted = 0;
        double examPctSum = 0.0;
        for (BizExamAttempt a : examList) {
            if ("SUBMITTED".equals(a.getStatus())) {
                examSubmitted++;
                if (a.getObtainedScore() != null && a.getTotalScore() != null
                        && a.getTotalScore().compareTo(BigDecimal.ZERO) > 0) {
                    examPctSum += a.getObtainedScore().doubleValue() * 100.0 / a.getTotalScore().doubleValue();
                }
            }
            if (a.getStartedAt() != null) {
                Map<String, Object> pt = trendMap.get(a.getStartedAt().toLocalDate());
                if (pt != null) {
                    pt.put("examAttempts", ((Integer) pt.get("examAttempts")) + 1);
                }
            }
        }
        Map<String, Object> examStats = new LinkedHashMap<String, Object>();
        examStats.put("totalAttempts", examTotal);
        examStats.put("submittedAttempts", examSubmitted);
        examStats.put("avgScoreRate", examSubmitted == 0 ? 0.0 : Math.round((examPctSum / examSubmitted) * 10.0) / 10.0);

        // 4. 自适应备考路线图
        Long totalRoadmaps = studyRoadmapMapper.selectCount(new LambdaQueryWrapper<BizStudyRoadmap>());
        Long activeRoadmaps = studyRoadmapMapper.selectCount(new LambdaQueryWrapper<BizStudyRoadmap>()
                .eq(BizStudyRoadmap::getStatus, "ACTIVE"));
        Map<String, Object> roadmapStats = new LinkedHashMap<String, Object>();
        roadmapStats.put("totalRoadmaps", totalRoadmaps == null ? 0L : totalRoadmaps);
        roadmapStats.put("activeRoadmaps", activeRoadmaps == null ? 0L : activeRoadmaps);

        Map<String, Object> resp = new LinkedHashMap<String, Object>();
        resp.put("focus", focusStats);
        resp.put("quiz", quizStats);
        resp.put("exam", examStats);
        resp.put("roadmap", roadmapStats);
        resp.put("trend7d", new ArrayList<Map<String, Object>>(trendMap.values()));
        return Result.success(resp);
    }
}
