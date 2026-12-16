package com.card.learn.module.learning.controller;

import com.card.learn.common.model.Result;
import com.card.learn.infrastructure.security.SecurityUtils;
import com.card.learn.module.learning.model.dto.OfflineSyncPushDTO;
import com.card.learn.module.learning.model.vo.OfflineSyncPackVO;
import com.card.learn.module.learning.model.vo.OfflineSyncPushResultVO;
import com.card.learn.module.learning.model.vo.OfflineSyncStatusVO;
import com.card.learn.module.learning.service.IOfflineSyncService;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 离线增量同步控制器（v1.8，登录态鉴权）
 */
@RestController
@RequestMapping("/learning/sync")
@Api(tags = "离线增量同步")
@RequiredArgsConstructor
public class OfflineSyncController {

    private final IOfflineSyncService offlineSyncService;
    private final SecurityUtils securityUtils;

    @GetMapping("/pack")
    @ApiOperation("按科目或卡组增量拉取离线卡片包")
    public Result<OfflineSyncPackVO> pullPack(
            @RequestParam(value = "subjectId", required = false) Long subjectId,
            @RequestParam(value = "deckId", required = false) Long deckId,
            @RequestParam(value = "updatedAfter", required = false) String updatedAfter) {
        return Result.success(offlineSyncService.pullPack(
                securityUtils.getCurrentUserId(), subjectId, deckId, updatedAfter));
    }

    @PostMapping("/push")
    @ApiOperation("幂等批量上行离线复习记录")
    public Result<OfflineSyncPushResultVO> pushEvents(@RequestBody OfflineSyncPushDTO dto) {
        return Result.success(offlineSyncService.pushEvents(securityUtils.getCurrentUserId(), dto));
    }

    @GetMapping("/status")
    @ApiOperation("获取离线同步状态与可下载科目概览")
    public Result<OfflineSyncStatusVO> getStatus() {
        return Result.success(offlineSyncService.getStatus(securityUtils.getCurrentUserId()));
    }
}
