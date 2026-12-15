package com.card.learn.module.ai.controller;

import com.card.learn.common.model.Result;
import com.card.learn.module.ai.model.dto.AiConfigUpdateDTO;
import com.card.learn.module.ai.model.vo.AiConfigTestVO;
import com.card.learn.module.ai.model.vo.AiConfigVO;
import com.card.learn.module.ai.service.AiConfigService;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * AI 动态配置管理控制器（管理员，权限由 SecurityConfig 控制）
 */
@RestController
@RequestMapping("/ai/config")
@Api(tags = "AI 配置管理")
@RequiredArgsConstructor
public class AiConfigController {

    private final AiConfigService aiConfigService;

    @GetMapping
    @ApiOperation("获取 AI 配置（API Key 脱敏）")
    public Result<AiConfigVO> getConfig() {
        return Result.success(aiConfigService.getConfigVO());
    }

    @PutMapping
    @ApiOperation("更新 AI 配置")
    public Result<AiConfigVO> updateConfig(@RequestBody AiConfigUpdateDTO dto) {
        return Result.success(aiConfigService.updateConfig(dto));
    }

    @PostMapping("/test")
    @ApiOperation("测试 AI 连通性")
    public Result<AiConfigTestVO> testConnection() {
        return Result.success(aiConfigService.testConnection());
    }
}
