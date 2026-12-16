package com.card.learn.module.content.model.dto;

import lombok.Data;

/**
 * 批量导入确认提交 DTO（v1.7）
 */
@Data
public class ImportCommitDTO {

    /** 预演阶段返回的 previewToken */
    private String previewToken;

    /** 入库目标：PUBLISHED / AUDIT */
    private String target = "PUBLISHED";

    /** 重复策略：SKIP / UPDATE */
    private String duplicateStrategy = "SKIP";

    /** 是否按 chapterPath 自动创建/绑定章节 */
    private Boolean autoCreateChapter = Boolean.TRUE;
}
