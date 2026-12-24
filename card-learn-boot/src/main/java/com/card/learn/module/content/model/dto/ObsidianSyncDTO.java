package com.card.learn.module.content.model.dto;

import lombok.Data;

import java.io.Serializable;

/**
 * Obsidian Markdown 增量同步请求（v3.4）
 */
@Data
public class ObsidianSyncDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 用户粘贴/上传的带 Frontmatter Markdown 文本 */
    private String markdownText;

    /** true=仅预演差异不落库；false=确认应用变更 */
    private Boolean dryRun;
}
