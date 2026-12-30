package com.card.learn.module.system.controller;

import com.card.learn.common.model.Result;
import com.card.learn.module.system.model.dto.LearnPlatformConfigDTO;
import com.card.learn.module.system.service.ILearnPlatformConfigService;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/**
 * 学习端全模块统一配置控制器（v6.8）
 * <p>/system/learn-config/** 受 SecurityConfig 管理员角色保护；/learning/platform-config 对所有登录用户开放读取。</p>
 */
@RestController
@Api(tags = "学习端模块与规则配置中心")
@RequiredArgsConstructor
public class LearnPlatformConfigController {

    private final ILearnPlatformConfigService learnPlatformConfigService;

    @GetMapping("/system/learn-config")
    @ApiOperation("管理后台获取学习端全模块配置")
    public Result<LearnPlatformConfigDTO> getAdminConfig() {
        return Result.success(learnPlatformConfigService.getConfig());
    }

    @PutMapping("/system/learn-config")
    @ApiOperation("管理后台更新学习端全模块配置")
    public Result<LearnPlatformConfigDTO> updateAdminConfig(@RequestBody LearnPlatformConfigDTO dto) {
        return Result.success(learnPlatformConfigService.saveConfig(dto));
    }

    @PostMapping("/system/learn-config/reset")
    @ApiOperation("管理后台重置学习端配置为默认值")
    public Result<LearnPlatformConfigDTO> resetAdminConfig() {
        return Result.success(learnPlatformConfigService.resetConfig());
    }

    @GetMapping("/learning/platform-config")
    @ApiOperation("学习端读取当前生效的平台入口与业务规则配置")
    public Result<LearnPlatformConfigDTO> getLearnerConfig() {
        return Result.success(learnPlatformConfigService.getConfig());
    }
}
