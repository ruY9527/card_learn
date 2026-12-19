package com.card.learn.module.learning.controller;

import com.card.learn.common.model.Result;
import com.card.learn.infrastructure.security.SecurityUtils;
import com.card.learn.module.learning.model.dto.FsrsSettingsDTO;
import com.card.learn.module.learning.model.vo.FsrsCalibrateResultVO;
import com.card.learn.module.learning.model.vo.FsrsCardPreviewVO;
import com.card.learn.module.learning.model.vo.FsrsForecastVO;
import com.card.learn.module.learning.model.vo.FsrsMigrateResultVO;
import com.card.learn.module.learning.model.vo.FsrsSettingsVO;
import com.card.learn.module.learning.service.IFsrsService;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * FSRS-4.5 记忆算法预览、负荷模拟与配置控制器（v1.9，登录态鉴权）
 */
@RestController
@RequestMapping("/learning/fsrs")
@Api(tags = "FSRS记忆算法")
@RequiredArgsConstructor
public class FsrsController {

    private final IFsrsService fsrsService;
    private final SecurityUtils securityUtils;

    @GetMapping("/preview/{cardId}")
    @ApiOperation("预览单卡 FSRS 四档评分预计下次间隔")
    public Result<FsrsCardPreviewVO> previewCard(@PathVariable Long cardId) {
        return Result.success(fsrsService.previewCard(securityUtils.getCurrentUserId(), cardId));
    }

    @GetMapping("/retention-forecast")
    @ApiOperation("预测未来 N 天复习负荷与保留率曲线")
    public Result<FsrsForecastVO> forecastRetention(
            @RequestParam(value = "days", defaultValue = "14") Integer days,
            @RequestParam(value = "simulateRetention", required = false) Double simulateRetention) {
        return Result.success(fsrsService.forecastRetention(
                securityUtils.getCurrentUserId(), days, simulateRetention));
    }

    @PostMapping("/migrate")
    @ApiOperation("一键将存量 SM-2 进度迁移至 FSRS 并切换算法")
    public Result<FsrsMigrateResultVO> migrate(@RequestBody(required = false) FsrsSettingsDTO dto) {
        return Result.success(fsrsService.migrateAndEnable(securityUtils.getCurrentUserId(), dto));
    }

    @GetMapping("/settings")
    @ApiOperation("获取当前用户记忆调度算法配置")
    public Result<FsrsSettingsVO> getSettings() {
        return Result.success(fsrsService.getSettings(securityUtils.getCurrentUserId()));
    }

    @PutMapping("/settings")
    @ApiOperation("更新当前用户记忆调度算法配置")
    public Result<FsrsSettingsVO> updateSettings(@RequestBody FsrsSettingsDTO dto) {
        return Result.success(fsrsService.updateSettings(securityUtils.getCurrentUserId(), dto));
    }

    @PostMapping("/calibrate")
    @ApiOperation("基于个人复习历史校准 FSRS 稳定性系数")
    public Result<FsrsCalibrateResultVO> calibrate() {
        return Result.success(fsrsService.calibrate(securityUtils.getCurrentUserId()));
    }
}
