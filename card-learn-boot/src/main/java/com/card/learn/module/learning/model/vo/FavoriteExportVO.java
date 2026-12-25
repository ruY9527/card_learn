package com.card.learn.module.learning.model.vo;

import lombok.Data;

import java.io.Serializable;

/**
 * 收藏夹 Markdown 复盘清单导出结果（v4.1，供前端 downloadTextFile 下载）
 */
@Data
public class FavoriteExportVO implements Serializable {

    private static final long serialVersionUID = 1L;

    private String fileName;
    private String content;
    private String mimeType;
    private int cardCount;
}
