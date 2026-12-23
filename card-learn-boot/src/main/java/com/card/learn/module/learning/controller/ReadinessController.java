package com.card.learn.module.learning.controller;

import com.card.learn.common.exception.BusinessException;
import com.card.learn.common.model.Result;
import com.card.learn.infrastructure.security.SecurityUtils;
import com.card.learn.module.learning.algorithm.ExamReadinessCalculator.ReadinessResult;
import com.card.learn.module.learning.service.IReadinessService;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * 备考就绪度指数与阶段战报卡片控制器（v2.9，登录态鉴权）
 */
@RestController
@RequestMapping("/learning")
@Api(tags = "备考就绪度与阶段战报")
@RequiredArgsConstructor
public class ReadinessController {

    private final SecurityUtils securityUtils;
    private final IReadinessService readinessService;

    @GetMapping("/readiness")
    @ApiOperation("融合 FSRS/路线图/模考/专注四维指标的备考就绪度指数(0-100)")
    public Result<ReadinessResult> readiness() {
        return Result.success(readinessService.getReadiness(requireUserId()));
    }

    @GetMapping("/report/milestone-card")
    @ApiOperation("阶段/年度学习战报卡片（30d / 100d / year）")
    public Result<Map<String, Object>> milestoneCard(
            @RequestParam(value = "range", defaultValue = "30d") String range) {
        return Result.success(readinessService.getMilestoneCard(requireUserId(), range));
    }

    private Long requireUserId() {
        Long userId = securityUtils.getCurrentUserId();
        if (userId == null) {
            throw new BusinessException("请先登录");
        }
        return userId;
    }
}
