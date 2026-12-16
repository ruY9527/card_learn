package com.card.learn.module.content.model.vo;

import lombok.Data;

import java.util.ArrayList;
import java.util.List;

/**
 * 批量导入预演（Dry-Run）结果 VO（v1.7）
 */
@Data
public class ImportPreviewVO {

    private String previewToken;

    private String detectedFormat;

    private String fileName;

    private Long subjectId;

    private Integer totalCount = 0;

    private Integer duplicateCount = 0;

    private Integer errorCount = 0;

    private List<String> errors = new ArrayList<String>();

    /** 前 50 条解析预览 */
    private List<ImportCardItem> previewItems = new ArrayList<ImportCardItem>();
}
