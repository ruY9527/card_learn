package com.card.learn.module.learning.model.vo;

import lombok.Data;

import java.io.Serializable;

/**
 * 最慢 Top3 卡片
 */
@Data
public class QuizSlowCardVO implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long cardId;
    private String frontContent;
    private Integer timeSpentSec;
    private Integer resultStatus;
}
