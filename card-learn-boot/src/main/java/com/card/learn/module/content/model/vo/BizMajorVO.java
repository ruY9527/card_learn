package com.card.learn.module.content.model.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 专业VO（字段与 BizMajor 实体完全一致，仅用于对外返回）
 */
@Data
public class BizMajorVO implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long majorId;

    private String majorName;

    private String stageCode;

    private String stageName;

    private Integer sortOrder;

    private String description;

    private String status;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime updateTime;

    private Long createBy;

    private Long updateBy;
}
