package com.card.learn.module.system.model.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 系统请求日志VO（字段与 SysRequestLog 实体完全一致，仅用于对外返回）
 */
@Data
public class SysRequestLogVO implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long id;

    private String requestMethod;

    private String requestUrl;

    private String className;

    private String methodName;

    private String requestParams;

    private String responseResult;

    private Long executionTime;

    private String status;

    private String errorMsg;

    private String ipAddress;

    private Long userId;

    private String userName;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;

    private Long createBy;

    private Long updateBy;
}
