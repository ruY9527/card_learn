package com.card.learn.module.learning.model.vo;

import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 试卷列表项 VO（v2.0）
 */
@Data
public class ExamPaperVO implements Serializable {
    private static final long serialVersionUID = 1L;

    private Long paperId;
    private Long subjectId;
    private String title;
    private Integer examYear;
    private String paperType;
    private Integer durationMinutes;
    private BigDecimal totalScore;
    private Integer questionCount;
    private String status;
    private LocalDateTime createTime;

    /** 学习端聚合字段 */
    private Integer attemptCount;
    private BigDecimal bestScore;
}
