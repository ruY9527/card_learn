package com.card.learn.module.question.model.entity;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 独立单题刷题作答流水表实体（v7.2）
 */
@Data
@TableName("biz_question_attempt")
public class BizQuestionAttempt implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(value = "attempt_id", type = IdType.AUTO)
    private Long attemptId;

    private Long userId;

    private Long questionId;

    private Long sourceCardId;

    /** CARD_PRACTICE/BANK_DRILL/WRONG_RETRY/EXAM_PAPER */
    private String practiceScene;

    private String userAnswer;

    private Integer isCorrect;

    private Integer spentSeconds;

    private String mistakeReasonTag;

    @TableField(fill = FieldFill.INSERT)
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;
}
