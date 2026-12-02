package com.card.learn.module.incentive.controller;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.card.learn.common.model.Result;
import com.card.learn.module.incentive.service.IIncentiveService;
import com.card.learn.module.incentive.model.vo.AchievementStatsVO;
import com.card.learn.module.incentive.model.vo.AchievementVO;
import com.card.learn.module.incentive.model.vo.LearningGoalVO;
import com.card.learn.module.incentive.model.vo.RankVO;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 管理端-激励系统Controller
 */
@RestController
@RequestMapping("/admin/incentive")
@Api(tags = "管理端-激励系统")
@RequiredArgsConstructor
public class AdminIncentiveController {

    private final IIncentiveService incentiveService;

    // ==================== 成就管理 ====================

    @GetMapping("/achievement/list")
    @ApiOperation("获取所有成就列表")
    public Result<List<AchievementVO>> getAllAchievements(
            @RequestParam(required = false) String category) {
        return Result.success(incentiveService.getAchievementList(null, category));
    }

    @GetMapping("/achievement/stats")
    @ApiOperation("成就统计概览")
    public Result<AchievementStatsVO> getAchievementStats() {
        return Result.success(incentiveService.getAchievementStats());
    }

    // ==================== 目标管理 ====================

    @GetMapping("/goal/user")
    @ApiOperation("获取用户学习目标及提醒设置")
    public Result<LearningGoalVO> getUserGoal(@RequestParam Long userId) {
        return Result.success(incentiveService.getCurrentGoal(userId));
    }

    // ==================== 排行榜 ====================

    @GetMapping("/rank/total")
    @ApiOperation("管理端-总排行榜")
    public Result<Page<RankVO>> getTotalRank(
            @RequestParam(defaultValue = "1") int pageNum,
            @RequestParam(defaultValue = "20") int pageSize) {
        return Result.success(incentiveService.getTotalRank(pageNum, pageSize));
    }

    @GetMapping("/rank/week")
    @ApiOperation("管理端-周排行榜")
    public Result<Page<RankVO>> getWeekRank(
            @RequestParam(defaultValue = "1") int pageNum,
            @RequestParam(defaultValue = "20") int pageSize) {
        return Result.success(incentiveService.getWeekRank(pageNum, pageSize));
    }

    @GetMapping("/rank/streak")
    @ApiOperation("管理端-连击排行榜")
    public Result<Page<RankVO>> getStreakRank(
            @RequestParam(defaultValue = "1") int pageNum,
            @RequestParam(defaultValue = "20") int pageSize) {
        return Result.success(incentiveService.getStreakRank(pageNum, pageSize));
    }
}
