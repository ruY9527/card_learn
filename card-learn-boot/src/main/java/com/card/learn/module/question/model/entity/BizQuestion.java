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
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 统一独立题库主表实体（v7.2）
 */
@Data
@TableName("biz_question")
public class BizQuestion implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(value = "question_id", type = IdType.AUTO)
    private Long questionId;

    private Long subjectId;

    private Long chapterId;

    private String stageCode;

    /** SINGLE/MULTIPLE/JUDGE/FILL_BLANK/ESSAY/CODE/CASE_SUB */
    private String questionType;

    private Long sourceId;

    private Integer sourceYear;

    private String sourceDetail;

    private String originalQuestionNo;

    private String sourceUrl;

    private Long materialId;

    private Long parentQuestionId;

    /** ORIGINAL/NUMERICAL_CHANGE/CONDITION_TWIST/REVERSE_ASK */
    private String variationType;

    private String stem;

    private String optionsJson;

    private String answer;

    private String analysis;

    private String scoringRubricJson;

    private Integer difficultyLevel;

    private Integer examFrequency;

    private String contentHash;

    private Integer attemptCount;

    private Integer correctCount;

    private BigDecimal accuracyRate;

    private String scope;

    private String auditStatus;

    private String status;

    private Long legacyExamQuestionId;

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
