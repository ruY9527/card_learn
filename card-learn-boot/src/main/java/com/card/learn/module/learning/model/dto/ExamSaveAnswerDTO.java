package com.card.learn.module.learning.model.dto;

import lombok.Data;

import java.io.Serializable;

/**
 * 模考暂存单题答案 DTO（v2.0）
 */
@Data
public class ExamSaveAnswerDTO implements Serializable {
    private static final long serialVersionUID = 1L;

    private Long questionId;
    private String userAnswer;
    private Integer spentSeconds;
}
