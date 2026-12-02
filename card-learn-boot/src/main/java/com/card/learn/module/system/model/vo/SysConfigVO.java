package com.card.learn.module.system.model.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 系统配置VO（字段与 SysConfig 实体完全一致，仅用于对外返回）
 */
@Data
public class SysConfigVO implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long id;

    private String configKey;

    private String configValue;

    private String configName;

    private String configType;

    private String description;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime updateTime;

    private Long createBy;

    private Long updateBy;
}
