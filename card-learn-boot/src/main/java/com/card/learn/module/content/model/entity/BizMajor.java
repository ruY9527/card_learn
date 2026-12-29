package com.card.learn.module.content.model.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.io.Serializable;
import com.fasterxml.jackson.annotation.JsonFormat;
import java.time.LocalDateTime;

/**
 * 专业信息表
 */
@Data
@TableName("biz_major")
public class BizMajor implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(value = "major_id", type = IdType.AUTO)
    private Long majorId;

    private String majorName;

    /** 学段编码（v6.0：MIDDLE/HIGH/COLLEGE/POSTGRAD/CERT/GENERAL） */
    private String stageCode;

    /** 学段名称（v6.0） */
    private String stageName;

    /** 排序号（v6.0，越小越靠前） */
    private Integer sortOrder;

    private String description;

    /** 状态 */
    private String status;

    @TableField(fill = FieldFill.INSERT)
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime updateTime;

    /** 创建人 */
    private Long createBy;

    /** 修改人 */
    private Long updateBy;

}