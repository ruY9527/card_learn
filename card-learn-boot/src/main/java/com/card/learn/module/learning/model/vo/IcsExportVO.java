package com.card.learn.module.learning.model.vo;

import lombok.Data;

import java.io.Serializable;

/**
 * RFC 5545 iCalendar 导出结果（v3.2，供前端 downloadTextFile 下载）
 */
@Data
public class IcsExportVO implements Serializable {
    private static final long serialVersionUID = 1L;

    private String fileName;
    private String content;
    private String mimeType;
    private int eventCount;
}
