package com.card.learn.module.question.model.vo;

import lombok.Data;

import java.io.Serializable;

/**
 * 个人记忆备份中的刷题统计与解题心得条目 VO
 */
@Data
public class QuestionBackupItemVO implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long questionId;

    private Integer attemptCount;

    private Integer correctCount;

    private Integer wrongCount;

    private Integer lastIsCorrect;

    private Integer favorited;

    private String lastMistakeReason;

    private String personalNote;
}
