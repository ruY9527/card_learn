package com.card.learn.module.question.model.vo;

import lombok.Data;

import java.io.Serializable;

/**
 * 指定时间窗口内的用户刷题指标聚合 VO（供学习报告、备考就绪度使用）
 */
@Data
public class QuestionPeriodMetricsVO implements Serializable {

    private static final long serialVersionUID = 1L;

    private Integer attemptCount;

    private Integer correctCount;

    private Integer wrongCount;

    /** 正确率（0-100） */
    private Integer accuracyRate;
}
