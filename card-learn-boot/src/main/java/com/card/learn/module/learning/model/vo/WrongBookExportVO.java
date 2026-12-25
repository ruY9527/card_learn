package com.card.learn.module.learning.model.vo;

import lombok.Data;

import java.io.Serializable;

/**
 * 错题本 Markdown 复盘清单导出结果（v3.8，供前端 downloadTextFile 下载）
 */
@Data
public class WrongBookExportVO implements Serializable {

    private static final long serialVersionUID = 1L;

    private String fileName;
    private String content;
    private String mimeType;
    private int cardCount;
}
