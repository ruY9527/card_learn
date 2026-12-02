package com.card.learn.module.report.controller;

import com.card.learn.common.model.Result;
import com.card.learn.module.report.service.ILearningStatsService;
import com.card.learn.module.learning.model.vo.DailyLearnTrendVO;
import com.card.learn.module.report.model.vo.DashboardStatsVO;
import com.card.learn.module.report.model.vo.DayLearnDetailVO;
import com.card.learn.module.learning.model.vo.LearningStatsVO;
import com.card.learn.module.learning.model.vo.SubjectLearnStatsVO;
import com.card.learn.module.learning.model.vo.UserLearnRankVO;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Dashboard数据统计控制器
 */
@RestController
@RequestMapping("/dashboard")
@Api(tags = "数据看板")
@RequiredArgsConstructor
public class DashboardController {

    private final ILearningStatsService learningStatsService;

    @GetMapping("/stats")
    @ApiOperation("获取统计数据")
    public Result<DashboardStatsVO> getStats() {
        return Result.success(learningStatsService.getDashboardStats());
    }

    @GetMapping("/learning-stats")
    @ApiOperation("总体学习统计")
    public Result<LearningStatsVO> getLearningStats(
            @RequestParam(required = false) Long userId) {
        return Result.success(learningStatsService.getOverallStats(userId));
    }

    @GetMapping("/learn-trend")
    @ApiOperation("每日学习趋势")
    public Result<List<DailyLearnTrendVO>> getLearnTrend(
            @RequestParam(defaultValue = "30") Integer days,
            @RequestParam(required = false) Long userId) {
        return Result.success(learningStatsService.getDailyTrend(days, userId));
    }

    @GetMapping("/user-ranking")
    @ApiOperation("用户学习排行榜")
    public Result<List<UserLearnRankVO>> getUserRanking(
            @RequestParam(defaultValue = "10") Integer limit) {
        return Result.success(learningStatsService.getUserRanking(limit));
    }

    @GetMapping("/subject-stats")
    @ApiOperation("科目学习统计")
    public Result<List<SubjectLearnStatsVO>> getSubjectStats(
            @RequestParam(required = false) Long userId) {
        return Result.success(learningStatsService.getSubjectStats(userId));
    }

    @GetMapping("/day-detail")
    @ApiOperation("某日学习详情")
    public Result<DayLearnDetailVO> getDayDetail(
            @RequestParam Long userId,
            @RequestParam String date) {
        return Result.success(learningStatsService.getDayDetail(userId, date));
    }
}
