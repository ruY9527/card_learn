package com.card.learn.module.system.controller;

import com.card.learn.common.constant.AppMessages;
import com.card.learn.common.model.PageResultVO;
import com.card.learn.common.model.Result;
import com.card.learn.module.system.model.dto.RequestLogQueryDTO;
import com.card.learn.module.system.model.vo.RequestLogStatsVO;
import com.card.learn.module.system.model.vo.SysRequestLogVO;
import com.card.learn.module.system.service.ISysRequestLogService;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 系统请求日志控制器
 */
@RestController
@RequestMapping("/system/request-log")
@Api(tags = "请求日志管理")
@RequiredArgsConstructor
public class SysRequestLogController {

    private final ISysRequestLogService requestLogService;

    /**
     * 分页查询日志列表
     */
    @GetMapping("/list")
    @ApiOperation("分页查询日志列表")
    public Result<PageResultVO<SysRequestLogVO>> pageLogs(RequestLogQueryDTO queryDTO) {
        Page<SysRequestLogVO> page = requestLogService.pageLogVOs(queryDTO);
        PageResultVO<SysRequestLogVO> result = new PageResultVO<>(
                page.getRecords(), page.getTotal(), page.getCurrent(), page.getSize());
        return Result.success(result);
    }

    /**
     * 查询日志详情
     */
    @GetMapping("/{id}")
    @ApiOperation("查询日志详情")
    public Result<SysRequestLogVO> getLogById(@PathVariable Long id) {
        SysRequestLogVO log = requestLogService.getLogVOById(id);
        if (log == null) {
            return Result.error(AppMessages.LOG_NOT_FOUND);
        }
        return Result.success(log);
    }

    /**
     * 清理历史日志
     */
    @PostMapping("/clean")
    @ApiOperation("清理历史日志")
    public Result<Integer> cleanLogs(@RequestParam(defaultValue = "30") Integer days) {
        int count = requestLogService.cleanLogs(days);
        return Result.success(count);
    }

    /**
     * 获取日志统计信息
     */
    @GetMapping("/stats")
    @ApiOperation("获取日志统计信息")
    public Result<RequestLogStatsVO> getStats() {
        return Result.success(requestLogService.getStats());
    }

}
