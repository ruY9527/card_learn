package com.card.learn.infrastructure.aop;

import lombok.Data;

import java.io.Serializable;

/**
 * 请求日志记录载荷（infrastructure 层自有模型）。
 * 由业务模块的 {@link RequestLogRecorder} 实现转换为持久化实体，避免反向依赖模块实体。
 */
@Data
public class RequestLogRecord implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 请求方法(GET/POST/PUT/DELETE) */
    private String requestMethod;

    /** 请求URL */
    private String requestUrl;

    /** 类名 */
    private String className;

    /** 方法名 */
    private String methodName;

    /** 请求参数(JSON) */
    private String requestParams;

    /** 响应结果(JSON) */
    private String responseResult;

    /** 执行耗时(毫秒) */
    private Long executionTime;

    /** 执行状态(1成功 0失败) */
    private String status;

    /** 错误信息 */
    private String errorMsg;

    /** 请求IP地址 */
    private String ipAddress;

    /** 操作用户ID */
    private Long userId;

    /** 操作用户名 */
    private String userName;
}
