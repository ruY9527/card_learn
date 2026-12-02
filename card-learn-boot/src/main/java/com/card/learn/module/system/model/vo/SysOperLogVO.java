package com.card.learn.module.system.model.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 操作日志VO（字段与 SysOperLog 实体完全一致，仅用于对外返回）
 */
@Data
public class SysOperLogVO implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long operId;

    private String title;

    private Integer businessType;

    private String method;

    private String requestMethod;

    private Integer operatorType;

    private String operName;

    private String operUrl;

    private String operParam;

    private String jsonResult;

    private Integer status;

    private String errorMsg;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime operTime;

    private Long createBy;

    private Long updateBy;
}
