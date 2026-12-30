package com.card.learn.module.content.controller;

import com.card.learn.common.model.Result;
import com.card.learn.module.content.model.dto.MiniCardDTO;
import com.card.learn.module.content.model.dto.MiniCardQueryDTO;
import com.card.learn.module.content.model.dto.MiniMajorDTO;
import com.card.learn.module.content.model.dto.MiniSubjectDTO;
import com.card.learn.infrastructure.security.SecurityUtils;
import com.card.learn.module.content.model.vo.CardResourceVO;
import com.card.learn.module.content.model.vo.LearningStageVO;
import com.card.learn.module.content.service.IBizCardResourceService;
import com.card.learn.module.system.model.dto.SprintConfigDTO;
import com.card.learn.module.content.service.MiniCatalogService;
import com.card.learn.common.model.PageResultVO;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 小程序目录控制器（专业、科目、卡片浏览与推荐）
 */
@RestController
@RequestMapping("/miniprogram")
@Api(tags = "小程序公开接口")
@RequiredArgsConstructor
public class MiniCatalogController {

    private final MiniCatalogService miniCatalogService;
    private final IBizCardResourceService cardResourceService;
    private final SecurityUtils securityUtils;

    /**
     * 获取全学段列表（v6.0）
     */
    @GetMapping("/stages")
    @ApiOperation("获取全学段列表")
    public Result<List<LearningStageVO>> getStages() {
        return Result.success(miniCatalogService.listStages());
    }

    /**
     * 获取专业/学习方向列表（支持可选 stageCode 筛选）
     */
    @GetMapping("/majors")
    @ApiOperation("获取专业列表")
    public Result<List<MiniMajorDTO>> getMajors(@RequestParam(required = false) String stageCode) {
        return Result.success(miniCatalogService.listMajors(stageCode));
    }

    /**
     * 获取科目列表
     */
    @GetMapping("/subjects")
    @ApiOperation("获取科目列表")
    public Result<List<MiniSubjectDTO>> getSubjects(@RequestParam(required = false) Long majorId) {
        return Result.success(miniCatalogService.listSubjects(majorId));
    }

    /**
     * 分页获取卡片列表
     */
    @GetMapping("/cards")
    @ApiOperation("分页获取卡片")
    public Result<PageResultVO<MiniCardDTO>> getCards(MiniCardQueryDTO queryDTO) {
        return Result.success(miniCatalogService.pageCards(queryDTO));
    }

    /**
     * 获取卡片详情
     */
    @GetMapping("/cards/{id}")
    @ApiOperation("获取卡片详情")
    public Result<MiniCardDTO> getCardById(@PathVariable Long id) {
        return Result.success(miniCatalogService.getCardDetail(id));
    }

    /**
     * 获取卡片扩展资料列表（v6.7，游客可读公共资料，登录态同时返回个人补充）
     */
    @GetMapping("/cards/{id}/resources")
    @ApiOperation("获取卡片扩展资料")
    public Result<List<CardResourceVO>> getCardResources(@PathVariable Long id) {
        return Result.success(cardResourceService.listVisibleResources(
                id, securityUtils.getCurrentUserId(), securityUtils.isAdmin()));
    }

    /**
     * 获取今日推荐卡片（每个科目随机2条）
     *
     * @param majorId 专业ID（可选，不传则获取所有专业的推荐）
     */
    @GetMapping("/recommend")
    @ApiOperation("获取今日推荐卡片")
    public Result<List<MiniCardDTO>> getRecommendCards(@RequestParam(required = false) Long majorId) {
        return Result.success(miniCatalogService.listRecommendCards(majorId));
    }

    /**
     * 获取冲刺配置（倒计时）
     */
    @GetMapping("/sprint-config")
    @ApiOperation("获取冲刺配置")
    public Result<SprintConfigDTO> getSprintConfig() {
        return Result.success(miniCatalogService.getSprintConfig());
    }
}
