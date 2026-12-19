package com.card.learn.module.learning.model.vo;

import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 个人模考历史摘要 VO（v2.0）
 */
@Data
public class ExamAttemptSummaryVO implements Serializable {
    private static final long serialVersionUID = 1L;

    private Long attemptId;
    private Long paperId;
    private String paperTitle;
    private String status;
    private BigDecimal obtainedScore;
    private BigDecimal totalScore;
    private Integer correctCount;
    private Integer wrongCount;
    private Integer spentSeconds;
    private LocalDateTime startedAt;
    private LocalDateTime submittedAt;
}
