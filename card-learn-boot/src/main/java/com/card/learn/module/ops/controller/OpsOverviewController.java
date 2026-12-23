package com.card.learn.module.ops.controller;

import com.card.learn.common.model.Result;
import com.card.learn.module.ops.model.vo.OpsOverviewVO;
import com.card.learn.module.ops.service.IOpsOverviewService;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * v3.0 管理后台运营可观测总览控制器（/admin/** 由 SecurityConfig 强制管理员角色）
 */
@RestController
@RequestMapping("/admin/ops")
@Api(tags = "运营可观测总览")
@RequiredArgsConstructor
public class OpsOverviewController {

    private final IOpsOverviewService opsOverviewService;

    @GetMapping("/overview")
    @ApiOperation("聚合活跃、算法采纳、AI 运行健康与审核积压")
    public Result<OpsOverviewVO> overview() {
        return Result.success(opsOverviewService.getOverview());
    }
}
