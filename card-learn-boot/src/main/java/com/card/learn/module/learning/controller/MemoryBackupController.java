package com.card.learn.module.learning.controller;

import com.card.learn.common.exception.BusinessException;
import com.card.learn.common.model.Result;
import com.card.learn.infrastructure.security.SecurityUtils;
import com.card.learn.module.learning.service.IMemoryBackupService;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * 个人记忆资产全量备份与无损恢复控制器（v2.8，登录态鉴权）
 * <p>身份一律取自 SecurityUtils.getCurrentUserId()，严禁信任客户端传入的 userId。</p>
 */
@RestController
@RequestMapping("/learning/backup")
@Api(tags = "个人记忆资产备份")
@RequiredArgsConstructor
public class MemoryBackupController {

    private final SecurityUtils securityUtils;
    private final IMemoryBackupService memoryBackupService;

    @GetMapping("/export")
    @ApiOperation("导出当前用户完整记忆资产 JSON（不含密码/Token）")
    public Result<String> export() {
        Long userId = requireUserId();
        return Result.success(memoryBackupService.exportArchive(userId));
    }

    @PostMapping("/restore")
    @ApiOperation("预演统计或单事务幂等恢复学习进度/收藏/卡组/算法偏好")
    public Result<Map<String, Object>> restore(@RequestBody RestoreDTO dto) {
        Long userId = requireUserId();
        if (dto == null || dto.getArchive() == null || dto.getArchive().trim().isEmpty()) {
            throw new BusinessException("归档内容不能为空");
        }
        return Result.success(memoryBackupService.restoreArchive(
                userId, dto.getArchive(), Boolean.TRUE.equals(dto.getDryRun())));
    }

    private Long requireUserId() {
        Long userId = securityUtils.getCurrentUserId();
        if (userId == null) {
            throw new BusinessException("请先登录");
        }
        return userId;
    }

    @Data
    public static class RestoreDTO {
        private String archive;
        private Boolean dryRun;
    }
}
