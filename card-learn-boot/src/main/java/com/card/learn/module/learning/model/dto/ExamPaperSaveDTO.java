package com.card.learn.module.learning.model.dto;

import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 新建/编辑真题或模拟试卷 DTO（v2.0）
 */
@Data
public class ExamPaperSaveDTO implements Serializable {
    private static final long serialVersionUID = 1L;

    private Long subjectId;
    private String title;
    private Integer examYear;
    private String paperType;
    private Integer durationMinutes;
    private BigDecimal totalScore;
    private String status;
}
