package com.card.learn.module.learning.model.vo;

import lombok.Data;

import java.io.Serializable;

/**
 * 真题试卷导出结果（v3.1，供前端 downloadTextFile 下载）
 */
@Data
public class ExamPaperExportVO implements Serializable {
    private static final long serialVersionUID = 1L;

    private String format;
    private String fileName;
    private String content;
}
