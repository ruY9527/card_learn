package com.card.learn.module.question.model.entity;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 题目来源主表实体（v7.2）
 */
@Data
@TableName("biz_question_source")
public class BizQuestionSource implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(value = "source_id", type = IdType.AUTO)
    private Long sourceId;

    /** UNIFIED_EXAM/SCHOOL_EXAM/TEXTBOOK/WORKBOOK/MOCK_PAPER/AI_VARIANT/USER_CUSTOM */
    private String sourceType;

    private String stageCode;

    private Long subjectId;

    private String sourceName;

    private Integer examYear;

    private String organization;

    private String editionOrRegion;

    private Integer authorityLevel;

    private String referenceUrl;

    private String description;

    private String visibility;

    private String status;

    @TableLogic
    private String delFlag;

    private Long createBy;

    @TableField(fill = FieldFill.INSERT)
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime updateTime;
}
