package com.card.learn.module.content.model.vo;

import lombok.Data;

import java.io.Serializable;

/**
 * URL 安全预览探测结果 VO（v6.7）
 */
@Data
public class UrlPreviewVO implements Serializable {

    private static final long serialVersionUID = 1L;

    private String url;

    private String jumpUrl;

    private String embedUrl;

    /** ARTICLE / VIDEO / DOC */
    private String resourceType;

    private String platform;

    private String title;

    private Integer startSeconds;

    private String extractedSummary;

    /** OK / BROKEN / DEGRADED */
    private String fetchStatus;

    private String fetchMessage;
}
