package com.card.learn.module.question.model.vo;

import lombok.Data;

import java.io.Serializable;

/**
 * 统一题库概览统计 VO（管理端与学习端共用，v7.2）
 */
@Data
public class QuestionBankStatsVO implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long totalQuestions;

    private Long totalSources;

    private Long linkedQuestions;

    private Long unlinkedQuestions;

    private Long pendingRelCount;

    private Long realExamQuestions;

    private Long userAttemptedCount;

    private Long userWrongCount;

    private Long userFavoritedCount;
}
