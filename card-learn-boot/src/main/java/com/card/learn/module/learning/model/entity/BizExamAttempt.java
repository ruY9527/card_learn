package com.card.learn.module.learning.model.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 用户模考作答会话表实体（v2.0）
 */
@Data
@TableName("biz_exam_attempt")
public class BizExamAttempt implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(value = "attempt_id", type = IdType.AUTO)
    private Long attemptId;

    private Long paperId;
    private Long userId;
    private String status;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime startedAt;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime submittedAt;

    private Integer spentSeconds;
    private BigDecimal obtainedScore;
    private BigDecimal totalScore;
    private Integer correctCount;
    private Integer wrongCount;
    private String diagnosisJson;
}
