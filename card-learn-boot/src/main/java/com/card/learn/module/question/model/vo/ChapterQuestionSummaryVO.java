package com.card.learn.module.question.model.vo;

import lombok.Data;

import java.io.Serializable;

/**
 * 章节维度题库聚合统计 VO（v7.4 闭环）
 */
@Data
public class ChapterQuestionSummaryVO implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long chapterId;

    private Integer totalCount;

    private Integer realExamCount;

    private Integer attemptedCount;

    private Integer correctCount;

    private Integer wrongCount;

    private Integer accuracyRate;
}
