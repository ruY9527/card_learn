package com.card.learn.module.learning.model.dto;

import lombok.Data;

import java.io.Serializable;

/**
 * 真题试卷批量导入预演请求（v3.1，管理端）
 */
@Data
public class ExamPaperImportDTO implements Serializable {
    private static final long serialVersionUID = 1L;

    /** 试卷包文本（JSON 或结构化 Markdown） */
    private String content;

    /** 格式：AUTO / JSON / MARKDOWN，默认 AUTO */
    private String format;
}
