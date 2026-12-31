package com.card.learn.module.question.model.vo;

import lombok.Data;

import java.io.Serializable;

/**
 * 管理端题库健康度诊断报告 VO（v7.4 闭环）
 */
@Data
public class QuestionBankHealthVO implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long totalQuestions;

    private Long unlinkedQuestions;

    private Long missingAnalysisQuestions;

    private Long orphanRelCount;
}
