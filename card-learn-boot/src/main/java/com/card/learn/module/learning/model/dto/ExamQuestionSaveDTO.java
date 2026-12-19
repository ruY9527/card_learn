package com.card.learn.module.learning.model.dto;

import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 试卷题目新增 DTO（v2.0）
 */
@Data
public class ExamQuestionSaveDTO implements Serializable {
    private static final long serialVersionUID = 1L;

    private Long subjectId;
    private Long chapterId;
    private Long relatedCardId;
    private Integer questionNo;
    private String questionType;
    private String stem;
    private String optionsJson;
    private String answer;
    private String analysis;
    private BigDecimal score;
    private Integer difficultyLevel;
}
