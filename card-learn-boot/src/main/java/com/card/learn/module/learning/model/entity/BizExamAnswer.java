package com.card.learn.module.learning.model.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 用户模考逐题答题明细表实体（v2.0）
 */
@Data
@TableName("biz_exam_answer")
public class BizExamAnswer implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(value = "answer_id", type = IdType.AUTO)
    private Long answerId;

    private Long attemptId;
    private Long questionId;
    private String userAnswer;
    private Integer isCorrect;
    private BigDecimal scoreAwarded;
    private String aiFeedback;
    private Long convertedCardId;
    private Integer spentSeconds;
}
