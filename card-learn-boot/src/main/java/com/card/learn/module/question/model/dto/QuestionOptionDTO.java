package com.card.learn.module.question.model.dto;

import lombok.Data;

import java.io.Serializable;

/**
 * 客观题选项结构（v7.2）
 */
@Data
public class QuestionOptionDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 选项键：A / B / C / D / E */
    private String key;

    /** 选项文本（支持 Markdown/LaTeX） */
    private String text;
}
