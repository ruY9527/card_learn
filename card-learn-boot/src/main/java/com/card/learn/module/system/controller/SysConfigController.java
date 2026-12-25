package com.card.learn.module.system.controller;

import com.card.learn.common.constant.AppMessages;
import com.card.learn.common.model.Result;
import com.card.learn.module.system.model.dto.ConfigUpdateDTO;
import com.card.learn.module.system.model.dto.SprintConfigDTO;
import com.card.learn.module.system.model.dto.SprintConfigUpdateDTO;
import com.card.learn.module.system.model.entity.SysConfig;
import com.card.learn.module.system.model.vo.SysConfigVO;
import com.card.learn.module.system.service.ISysConfigService;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 系统配置管理Controller（管理端）
 */
@RestController
@RequestMapping("/system/config")
@Api(tags = "系统配置管理")
@RequiredArgsConstructor
public class SysConfigController {

    private final ISysConfigService configService;

    @GetMapping("/list")
    @ApiOperation("获取所有配置列表")
    public Result<List<SysConfigVO>> getAllConfigs() {
        return Result.success(configService.listConfigVOs());
    }

    @GetMapping("/{key}")
    @ApiOperation("根据配置键获取配置")
    public Result<SysConfigVO> getConfigByKey(@PathVariable String key) {
        SysConfigVO config = configService.getConfigVOByKey(key);
        return config == null ? Result.error(AppMessages.CONFIG_NOT_FOUND) : Result.success(config);
    }

    @PutMapping("/{key}")
    @ApiOperation("更新配置值")
    public Result<Void> updateConfig(@PathVariable String key, @RequestBody ConfigUpdateDTO body) {
        if (body.getValue() == null) {
            return Result.error(AppMessages.CONFIG_VALUE_REQUIRED);
        }
        return configService.updateConfigValue(key, body.getValue())
                ? Result.success() : Result.error(AppMessages.CONFIG_NOT_FOUND_OR_UPDATE_FAILED);
    }

    @PutMapping
    @ApiOperation("更新配置对象")
    public Result<Void> updateConfigEntity(@RequestBody SysConfig config) {
        if (config.getConfigKey() == null) {
            return Result.error(AppMessages.CONFIG_KEY_REQUIRED);
        }
        return configService.updateById(config)
                ? Result.success() : Result.error(AppMessages.CONFIG_UPDATE_FAILED);
    }

    @PutMapping("/batch")
    @ApiOperation("批量更新配置")
    public Result<Void> batchUpdateConfigs(@RequestBody List<SysConfig> configs) {
        for (SysConfig config : configs) {
            if (config.getConfigKey() != null && config.getConfigValue() != null) {
                configService.updateConfigValue(config.getConfigKey(), config.getConfigValue());
            }
        }
        return Result.success();
    }

    @PostMapping
    @ApiOperation("新增配置")
    public Result<Void> addConfig(@RequestBody @Validated SysConfig config) {
        if (config.getConfigKey() == null || config.getConfigValue() == null) {
            return Result.error(AppMessages.CONFIG_KEY_VALUE_REQUIRED);
        }
        if (configService.getConfigByKey(config.getConfigKey()) != null) {
            return Result.error(AppMessages.CONFIG_KEY_ALREADY_EXISTS);
        }
        configService.save(config);
        return Result.success();
    }

    @DeleteMapping("/{key}")
    @ApiOperation("删除配置")
    public Result<Void> deleteConfig(@PathVariable String key) {
        SysConfigVO config = configService.getConfigVOByKey(key);
        if (config == null) {
            return Result.error(AppMessages.CONFIG_NOT_FOUND);
        }
        configService.removeById(config.getId());
        return Result.success();
    }

    @GetMapping("/sprint")
    @ApiOperation("获取冲刺配置")
    public Result<SprintConfigDTO> getSprintConfig() {
        return Result.success(configService.getSprintConfig());
    }

    @PutMapping("/sprint")
    @ApiOperation("更新冲刺配置")
    public Result<Void> updateSprintConfig(@RequestBody SprintConfigUpdateDTO body) {
        if (body.getExamDate() != null) {
            configService.updateConfigValue("sprint_exam_date", body.getExamDate());
        }
        if (body.getExamName() != null) {
            configService.updateConfigValue("sprint_exam_name", body.getExamName());
        }
        if (body.getEnabled() != null) {
            configService.updateConfigValue("sprint_enabled", body.getEnabled());
        }
        return Result.success();
    }
}
