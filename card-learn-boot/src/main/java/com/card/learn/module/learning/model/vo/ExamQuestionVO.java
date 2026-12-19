package com.card.learn.module.learning.model.vo;

import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 试卷题目 VO（v2.0，开考态剥离 answer 与 analysis 防作弊）
 */
@Data
public class ExamQuestionVO implements Serializable {
    private static final long serialVersionUID = 1L;

    private Long questionId;
    private Long paperId;
    private Long subjectId;
    private Long chapterId;
    private Long relatedCardId;
    private Integer questionNo;
    private String questionType;
    private String stem;
    private String optionsJson;
    private BigDecimal score;
    private Integer difficultyLevel;

    /** 作答回显 */
    private String userAnswer;

    /** 以下字段仅在交卷报告或管理端返回 */
    private String answer;
    private String analysis;
    private Integer isCorrect;
    private BigDecimal scoreAwarded;
    private Long convertedCardId;
}
