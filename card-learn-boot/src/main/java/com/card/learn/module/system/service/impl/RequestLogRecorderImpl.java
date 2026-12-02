package com.card.learn.module.system.service.impl;

import com.card.learn.infrastructure.aop.RequestLogRecord;
import com.card.learn.infrastructure.aop.RequestLogRecorder;
import com.card.learn.module.system.model.entity.SysRequestLog;
import com.card.learn.module.system.service.ISysRequestLogService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/**
 * 请求日志记录端口实现。
 * 位于 system 模块，把 infrastructure 层的日志载荷转换为持久化实体。
 */
@Service
@RequiredArgsConstructor
public class RequestLogRecorderImpl implements RequestLogRecorder {

    private final ISysRequestLogService requestLogService;

    @Override
    public void recordAsync(RequestLogRecord record) {
        if (record == null) {
            return;
        }
        SysRequestLog log = new SysRequestLog();
        log.setRequestMethod(record.getRequestMethod());
        log.setRequestUrl(record.getRequestUrl());
        log.setClassName(record.getClassName());
        log.setMethodName(record.getMethodName());
        log.setRequestParams(record.getRequestParams());
        log.setResponseResult(record.getResponseResult());
        log.setExecutionTime(record.getExecutionTime());
        log.setStatus(record.getStatus());
        log.setErrorMsg(record.getErrorMsg());
        log.setIpAddress(record.getIpAddress());
        log.setUserId(record.getUserId());
        log.setUserName(record.getUserName());
        requestLogService.saveLogAsync(log);
    }
}
