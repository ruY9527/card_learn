package com.card.learn.module.ai.controller;

import com.card.learn.common.model.Result;
import com.card.learn.module.ai.model.dto.AiAdvancedPolicyDTO;
import com.card.learn.module.ai.model.dto.AiModelProfileDTO;
import com.card.learn.module.ai.model.vo.AiConfigTestVO;
import com.card.learn.module.ai.model.vo.AiModelAnalyticsVO;
import com.card.learn.module.ai.model.vo.AiModelProfileVO;
import com.card.learn.module.ai.service.IAiModelGatewayService;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * v7.0 多模型档案池、场景路由策略与性能分析控制器
 * <p>/ai/config/** 与 /ai/usage/** 受 SecurityConfig 管理员角色保护；/ai/models/available 与 /ai/discussion/scripts 对登录用户开放只读。</p>
 */
@RestController
@Api(tags = "AI 多模型网关与路由策略")
@RequiredArgsConstructor
public class AiGatewayController {

    private final IAiModelGatewayService gatewayService;

    @GetMapping("/ai/config/profiles")
    @ApiOperation("管理端查询全部模型档案（API Key 脱敏）")
    public Result<List<AiModelProfileVO>> listProfiles() {
        return Result.success(gatewayService.listAllProfiles());
    }

    @PostMapping("/ai/config/profiles")
    @ApiOperation("管理端新增模型档案")
    public Result<AiModelProfileVO> createProfile(@RequestBody AiModelProfileDTO dto) {
        return Result.success(gatewayService.createProfile(dto));
    }

    @PutMapping("/ai/config/profiles/{profileId}")
    @ApiOperation("管理端编辑模型档案")
    public Result<AiModelProfileVO> updateProfile(@PathVariable Long profileId,
                                                  @RequestBody AiModelProfileDTO dto) {
        return Result.success(gatewayService.updateProfile(profileId, dto));
    }

    @DeleteMapping("/ai/config/profiles/{profileId}")
    @ApiOperation("管理端删除模型档案")
    public Result<Void> deleteProfile(@PathVariable Long profileId) {
        gatewayService.deleteProfile(profileId);
        return Result.success();
    }

    @PostMapping("/ai/config/profiles/{profileId}/default")
    @ApiOperation("管理端设为全局默认模型")
    public Result<AiModelProfileVO> setDefault(@PathVariable Long profileId) {
        return Result.success(gatewayService.setDefaultProfile(profileId));
    }

    @PostMapping("/ai/config/profiles/{profileId}/test")
    @ApiOperation("管理端测试指定模型档案连通性与延迟")
    public Result<AiConfigTestVO> testProfile(@PathVariable Long profileId) {
        return Result.success(gatewayService.testProfileConnection(profileId));
    }

    @GetMapping("/ai/config/policy")
    @ApiOperation("管理端读取场景路由、上下文记忆与多AI协作策略")
    public Result<AiAdvancedPolicyDTO> getPolicy() {
        return Result.success(gatewayService.getPolicy());
    }

    @PutMapping("/ai/config/policy")
    @ApiOperation("管理端更新高级策略")
    public Result<AiAdvancedPolicyDTO> savePolicy(@RequestBody AiAdvancedPolicyDTO dto) {
        return Result.success(gatewayService.savePolicy(dto));
    }

    @PostMapping("/ai/config/policy/reset")
    @ApiOperation("管理端重置高级策略为默认值")
    public Result<AiAdvancedPolicyDTO> resetPolicy() {
        return Result.success(gatewayService.resetPolicy());
    }

    @GetMapping("/ai/usage/analytics")
    @ApiOperation("管理端查询按模型与场景维度的性能/成功率/预估成本")
    public Result<AiModelAnalyticsVO> getAnalytics(@RequestParam(defaultValue = "7") Integer days) {
        return Result.success(gatewayService.getAnalytics(days == null ? 7 : days));
    }

    @GetMapping("/ai/models/available")
    @ApiOperation("学习端获取允许前台切换的可用模型列表（无敏感字段）")
    public Result<List<AiModelProfileVO>> listLearnerModels() {
        return Result.success(gatewayService.listLearnerAvailableProfiles());
    }

    @GetMapping("/ai/discussion/scripts")
    @ApiOperation("学习端获取可用的多 AI 圆桌协作剧本与上下文策略摘要")
    public Result<AiAdvancedPolicyDTO.DiscussionPolicy> getDiscussionScripts() {
        return Result.success(gatewayService.getPolicy().getDiscussionPolicy());
    }
}
