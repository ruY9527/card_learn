package com.card.learn.infrastructure.aop;

/**
 * 请求日志记录端口。
 * infrastructure 层只依赖该抽象，持久化实现由 system 模块提供。
 */
public interface RequestLogRecorder {

    /**
     * 异步保存请求日志（实现方需保证不影响主业务流程）
     */
    void recordAsync(RequestLogRecord record);
}
