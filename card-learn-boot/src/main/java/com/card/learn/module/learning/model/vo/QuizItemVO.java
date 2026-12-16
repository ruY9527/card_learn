package com.card.learn.module.learning.model.vo;

import lombok.Data;

import java.io.Serializable;

/**
 * 快测题目（前端按 seqNo 作答）
 */
@Data
public class QuizItemVO implements Serializable {

    private static final long serialVersionUID = 1L;

    private Integer seqNo;
    private Long cardId;
    private Long subjectId;
    private Long chapterId;
    private String cardType;
    private String frontContent;
    private String backContent;
}
