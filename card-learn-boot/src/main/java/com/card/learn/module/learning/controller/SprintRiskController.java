package com.card.learn.module.learning.controller;

import com.card.learn.common.model.Result;
import com.card.learn.infrastructure.security.SecurityUtils;
import com.card.learn.module.learning.sprint.SprintRiskService;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * 考前高危遗忘风险预测与速查讲义导出控制器（v2.3）
 */
@RestController
@RequestMapping("/learning/sprint")
@Api(tags = "考前押题与速查讲义")
@RequiredArgsConstructor
public class SprintRiskController {

    private final SprintRiskService sprintRiskService;
    private final SecurityUtils securityUtils;

    @GetMapping("/risk-report")
    @ApiOperation("获取个人考前失分高危考点 Top-K 报告")
    public Result<Map<String, Object>> getRiskReport(
            @RequestParam(value = "subjectId", required = false) Long subjectId,
            @RequestParam(value = "topK", defaultValue = "20") Integer topK) {
        return Result.success(sprintRiskService.buildRiskReport(
                securityUtils.getCurrentUserId(), subjectId, topK));
    }

    @GetMapping("/cheat-sheet")
    @ApiOperation("导出个人考前高危考点 Markdown 速查讲义")
    public Result<String> exportCheatSheet(
            @RequestParam(value = "subjectId", required = false) Long subjectId,
            @RequestParam(value = "topK", defaultValue = "30") Integer topK) {
        return Result.success(sprintRiskService.exportCheatSheet(
                securityUtils.getCurrentUserId(), subjectId, topK));
    }
}
