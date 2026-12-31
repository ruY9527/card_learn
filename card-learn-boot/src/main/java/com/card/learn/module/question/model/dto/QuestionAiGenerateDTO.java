package com.card.learn.module.question.model.dto;

import lombok.Data;

import java.io.Serializable;

/**
 * AI 双向生产（以卡出题 / 以题生卡）请求 DTO（v7.3）
 */
@Data
public class QuestionAiGenerateDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 以卡出题时传入 cardId */
    private Long cardId;

    /** 以题生卡时传入 questionId */
    private Long questionId;

    /** 期望生成的题型：SINGLE / MULTIPLE / JUDGE / ESSAY */
    private String questionType;

    /** 期望生成的卡片类型：QA / CLOZE */
    private String cardType;

    /** 生成题目数量（1-3，默认 2） */
    private Integer count;

    /** 是否直接落库并自动写入题卡关联（false 则仅返回草稿预览） */
    private Boolean persist;
}
