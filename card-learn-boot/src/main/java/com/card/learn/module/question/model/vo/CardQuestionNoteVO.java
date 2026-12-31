package com.card.learn.module.question.model.vo;

import lombok.Data;

import java.io.Serializable;

/**
 * 卡片关联题目的用户解题心得桥接 VO（v7.4 闭环）
 */
@Data
public class CardQuestionNoteVO implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long questionId;

    private String stemSummary;

    private String sourceBadge;

    private Integer lastIsCorrect;

    private String lastMistakeReason;

    private String personalNote;
}
