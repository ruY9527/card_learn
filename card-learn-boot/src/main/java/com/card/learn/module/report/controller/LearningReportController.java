package com.card.learn.module.report.controller;

import lombok.RequiredArgsConstructor;
import com.card.learn.common.constant.AppMessages;
import com.card.learn.common.model.Result;
import com.card.learn.module.report.model.dto.ReportQueryDTO;
import com.card.learn.module.report.service.IReportService;
import com.card.learn.module.learning.service.IWeakPointService;
import com.card.learn.common.model.PageResultVO;
import com.card.learn.module.report.model.vo.ReportDetailVO;
import com.card.learn.module.report.model.vo.ReportListVO;
import com.card.learn.module.learning.model.vo.WeakPointVO;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 学习报告控制器
 */
@RestController
@RequestMapping("/learning")
@Api(tags = "学习报告")
@RequiredArgsConstructor
public class LearningReportController {

    private final IReportService reportService;

    private final IWeakPointService weakPointService;

    @GetMapping("/report/current")
    @ApiOperation("获取当前周期报告")
    public Result<ReportDetailVO> getCurrentReport(
            @RequestParam(defaultValue = "weekly") String type,
            @RequestParam(required = false) Long userId) {
        ReportDetailVO report = reportService.getCurrentReport(userId, type);
        return Result.success(report);
    }

    @GetMapping("/report/history")
    @ApiOperation("获取历史报告列表")
    public Result<PageResultVO<ReportListVO>> getHistoryReports(
            @RequestParam(defaultValue = "weekly") String type,
            @RequestParam(defaultValue = "1") Integer page,
            @RequestParam(defaultValue = "4") Integer size,
            @RequestParam(required = false) Long userId) {
        List<ReportListVO> records = reportService.getHistoryReports(userId, type, page, size);
        long total = reportService.getHistoryReportCount(userId, type);

        PageResultVO<ReportListVO> result = new PageResultVO<>(records, total, (long) page, (long) size);
        return Result.success(result);
    }

    @GetMapping("/report/{id}")
    @ApiOperation("获取指定报告详情")
    public Result<ReportDetailVO> getReportById(
            @PathVariable Long id,
            @RequestParam(required = false) Long userId) {
        ReportDetailVO report = reportService.getReportById(id, userId);
        if (report == null) {
            return Result.error(AppMessages.REPORT_NOT_FOUND);
        }
        return Result.success(report);
    }

    @GetMapping("/weak-points")
    @ApiOperation("获取薄弱点列表")
    public Result<PageResultVO<WeakPointVO>> getWeakPoints(
            @RequestParam(defaultValue = "1") Integer page,
            @RequestParam(defaultValue = "20") Integer size,
            @RequestParam(required = false) Long userId) {
        List<WeakPointVO> records = weakPointService.getWeakPoints(userId, page, size);
        long total = weakPointService.getWeakPointCount(userId);

        PageResultVO<WeakPointVO> result = new PageResultVO<>(records, total, (long) page, (long) size);
        return Result.success(result);
    }

    @PostMapping("/weak-points/{cardId}/review")
    @ApiOperation("标记薄弱点已复习")
    public Result<Void> markWeakPointReviewed(
            @PathVariable Long cardId,
            @RequestParam(required = false) Long userId) {
        weakPointService.markReviewed(userId, cardId);
        return Result.success(null);
    }
}
