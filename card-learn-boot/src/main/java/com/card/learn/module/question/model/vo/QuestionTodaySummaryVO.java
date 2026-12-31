package com.card.learn.module.question.model.vo;

import lombok.Data;

import java.io.Serializable;

/**
 * 学习端首页今日刷题与错题摘要 VO（v7.4 闭环）
 */
@Data
public class QuestionTodaySummaryVO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 今日作答题次 */
    private Long todayAttemptCount;

    /** 今日答对题次 */
    private Long todayCorrectCount;

    /** 当前待攻克错题数 */
    private Long totalWrongCount;

    /** 收藏题目数 */
    private Long totalFavoritedCount;

    /** 累计已刷独立题数 */
    private Long totalAttemptedQuestions;

    /** 今日正确率（0-100） */
    private Integer todayAccuracyRate;
}
