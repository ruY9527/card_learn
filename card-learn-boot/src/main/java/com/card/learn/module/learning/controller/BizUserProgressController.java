package com.card.learn.module.learning.controller;

import com.card.learn.common.model.Result;
import com.card.learn.module.learning.model.entity.BizUserProgress;
import com.card.learn.module.learning.model.vo.BizUserProgressVO;
import com.card.learn.module.learning.model.vo.ProgressStatsVO;
import com.card.learn.module.learning.service.IBizUserProgressService;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 用户学习进度控制器（小程序端公开接口）
 */
@RestController
@RequestMapping("/progress")
@Api(tags = "学习进度管理")
@RequiredArgsConstructor
public class BizUserProgressController {

    private final IBizUserProgressService progressService;

    @PostMapping
    @ApiOperation("更新学习进度")
    public Result<Void> updateProgress(@RequestBody BizUserProgress progress) {
        progressService.updateProgress(progress);
        return Result.success();
    }

    @GetMapping("/list")
    @ApiOperation("获取用户学习进度列表")
    public Result<List<BizUserProgressVO>> list(@RequestParam(required = false) Long userId) {
        return Result.success(progressService.listProgressVOs(userId));
    }

    @GetMapping("/stats")
    @ApiOperation("获取学习统计数据")
    public Result<ProgressStatsVO> stats(@RequestParam(required = false) Long userId,
                                          @RequestParam(required = false) Long subjectId) {
        return Result.success(progressService.getProgressStats(userId, subjectId));
    }

    @GetMapping("/needReview")
    @ApiOperation("获取待复习卡片列表")
    public Result<List<BizUserProgressVO>> needReview(@RequestParam(required = false) Long userId) {
        return Result.success(progressService.listNeedReviewVOs(userId));
    }

}
