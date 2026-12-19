package com.card.learn.module.learning.controller;

import com.card.learn.common.model.Result;
import com.card.learn.infrastructure.security.SecurityUtils;
import com.card.learn.module.learning.model.dto.RoadmapCreateDTO;
import com.card.learn.module.learning.model.dto.RoadmapReplanDTO;
import com.card.learn.module.learning.model.vo.RoadmapDetailVO;
import com.card.learn.module.learning.model.vo.RoadmapTodayVO;
import com.card.learn.module.learning.service.IStudyRoadmapService;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 自适应备考路线图控制器（v1.9，登录态鉴权）
 */
@RestController
@RequestMapping("/learning/roadmap")
@Api(tags = "自适应备考路线图")
@RequiredArgsConstructor
public class StudyRoadmapController {

    private final IStudyRoadmapService roadmapService;
    private final SecurityUtils securityUtils;

    @PostMapping
    @ApiOperation("创建或替换当前活跃备考路线图")
    public Result<RoadmapDetailVO> createRoadmap(@RequestBody RoadmapCreateDTO dto) {
        return Result.success(roadmapService.createRoadmap(securityUtils.getCurrentUserId(), dto));
    }

    @GetMapping("/active")
    @ApiOperation("查询当前活跃备考路线图与周里程碑")
    public Result<RoadmapDetailVO> getActiveRoadmap() {
        return Result.success(roadmapService.getActiveRoadmap(securityUtils.getCurrentUserId()));
    }

    @GetMapping("/today")
    @ApiOperation("获取今日备考统一执行清单（今日新学 + 今日复习）")
    public Result<RoadmapTodayVO> getTodayTasks() {
        return Result.success(roadmapService.getTodayTasks(securityUtils.getCurrentUserId()));
    }

    @PostMapping("/replan")
    @ApiOperation("按剩余天数与未学卡片一键动态重排路线图")
    public Result<RoadmapDetailVO> replan(@RequestBody(required = false) RoadmapReplanDTO dto) {
        return Result.success(roadmapService.replanActiveRoadmap(securityUtils.getCurrentUserId(), dto));
    }

    @DeleteMapping("/{roadmapId}")
    @ApiOperation("删除个人备考路线图")
    public Result<Void> deleteRoadmap(@PathVariable Long roadmapId) {
        roadmapService.deleteRoadmap(securityUtils.getCurrentUserId(), roadmapId);
        return Result.success();
    }
}
