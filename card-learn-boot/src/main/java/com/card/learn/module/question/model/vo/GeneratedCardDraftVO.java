package com.card.learn.module.question.model.vo;

import lombok.Data;

import java.io.Serializable;

/**
 * AI 以题生卡结果草稿/落库 VO（v7.3）
 */
@Data
public class GeneratedCardDraftVO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 落库后的卡片 ID（仅 persist=true 时有值） */
    private Long cardId;

    private Long subjectId;

    private String cardType;

    private String frontContent;

    private String backContent;

    private Integer difficultyLevel;

    private String relationNote;

    private String modelName;
}
