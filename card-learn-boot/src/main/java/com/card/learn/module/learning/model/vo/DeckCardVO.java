package com.card.learn.module.learning.model.vo;

import lombok.Data;

import java.io.Serializable;

/**
 * 卡组内卡片摘要
 */
@Data
public class DeckCardVO implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long cardId;
    private Long subjectId;
    private String subjectName;
    private String frontContent;
    private String backContent;
    private String cardType;
    private Integer clozeCount;
    private Integer sortOrder;
    private Integer status;
}
