package com.card.learn.module.learning.model.vo;

import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * 开考会话 VO（v2.0）
 */
@Data
public class ExamStartVO implements Serializable {
    private static final long serialVersionUID = 1L;

    private Long attemptId;
    private Long paperId;
    private String title;
    private Integer durationMinutes;
    private BigDecimal totalScore;
    private LocalDateTime startedAt;
    private List<ExamQuestionVO> questions = new ArrayList<ExamQuestionVO>();
}
