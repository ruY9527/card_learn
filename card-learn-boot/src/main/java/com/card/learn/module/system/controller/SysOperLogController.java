package com.card.learn.module.system.controller;

import lombok.RequiredArgsConstructor;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.card.learn.common.model.Result;
import com.card.learn.module.system.model.dto.OperLogQueryDTO;
import com.card.learn.module.system.model.entity.SysOperLog;
import com.card.learn.module.system.service.ISysOperLogService;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import org.springframework.web.bind.annotation.*;
import com.card.learn.module.system.model.vo.SysOperLogVO;

/**
 * 操作日志控制器
 */
@RestController
@RequestMapping("/system/log")
@Api(tags = "操作日志管理")
@RequiredArgsConstructor
public class SysOperLogController {

    private final ISysOperLogService operLogService;

    @GetMapping("/page")
    @ApiOperation("分页查询操作日志")
    public Result<Page<SysOperLogVO>> page(OperLogQueryDTO queryDTO) {
        return Result.success(operLogService.pageLogVOs(queryDTO));
    }

    @GetMapping("/{id}")
    @ApiOperation("获取日志详情")
    public Result<SysOperLogVO> getById(@PathVariable Long id) {
        return Result.success(operLogService.getLogVOById(id));
    }

    @DeleteMapping("/{id}")
    @ApiOperation("删除日志")
    public Result<Void> delete(@PathVariable Long id) {
        operLogService.removeById(id);
        return Result.success();
    }

    @DeleteMapping("/clear")
    @ApiOperation("清空日志")
    public Result<Void> clear() {
        operLogService.clearLogs();
        return Result.success();
    }

}