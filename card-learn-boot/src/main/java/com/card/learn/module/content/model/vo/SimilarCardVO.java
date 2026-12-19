package com.card.learn.module.content.model.vo;

import lombok.Data;

import java.io.Serializable;

/**
 * 语义相似卡片 VO（v2.0）
 */
@Data
public class SimilarCardVO implements Serializable {
    private static final long serialVersionUID = 1L;

    private Long cardId;
    private Long subjectId;
    private Long chapterId;
    private String frontContent;
    private double similarity;
    private String source;
}
