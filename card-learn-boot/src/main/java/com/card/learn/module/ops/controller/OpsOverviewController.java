package com.card.learn.module.ops.controller;

import com.card.learn.common.exception.BusinessException;
import com.card.learn.common.model.Result;
import com.card.learn.infrastructure.security.SecurityUtils;
import com.card.learn.module.ops.model.vo.OpsOverviewVO;
import com.card.learn.module.ops.model.vo.RateLimitStatusVO;
import com.card.learn.module.ops.model.vo.SlowApiVO;
import com.card.learn.module.ops.service.IOpsOverviewService;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * v3.0 / v3.1 管理后台运营可观测总览控制器（/admin/** 由 SecurityConfig 强制管理员角色）
 */
@RestController
@RequestMapping("/admin/ops")
@Api(tags = "运营可观测总览")
@RequiredArgsConstructor
public class OpsOverviewController {

    private final IOpsOverviewService opsOverviewService;
    private final SecurityUtils securityUtils;

    @GetMapping("/overview")
    @ApiOperation("聚合活跃、算法采纳、AI 运行健康与审核积压")
    public Result<OpsOverviewVO> overview() {
        requireAdmin();
        return Result.success(opsOverviewService.getOverview());
    }

    @GetMapping("/slow-apis")
    @ApiOperation("近 24 小时最慢 Top-N 接口")
    public Result<List<SlowApiVO>> slowApis(@RequestParam(value = "limit", defaultValue = "10") int limit) {
        requireAdmin();
        return Result.success(opsOverviewService.getSlowApis(limit));
    }

    @GetMapping("/rate-limit-status")
    @ApiOperation("查看频控阈值与近 1 小时拦截次数")
    public Result<RateLimitStatusVO> rateLimitStatus() {
        requireAdmin();
        return Result.success(opsOverviewService.getRateLimitStatus());
    }

    private void requireAdmin() {
        if (!securityUtils.isAdmin()) {
            throw new BusinessException("仅管理员可访问运营总览");
        }
    }
}
