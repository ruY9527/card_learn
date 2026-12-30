package com.card.learn.module.content.model.dto;

import lombok.Data;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.Size;
import java.io.Serializable;

/**
 * 卡片扩展资料新增/更新请求 DTO（v6.7）
 */
@Data
public class CardResourceDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 资料类型：ARTICLE / VIDEO / DOC（留空时按 URL 自动推断） */
    private String resourceType;

    /** 资料标题（留空且开启 autoFetchSummary 时尝试自动抓取） */
    @Size(max = 200, message = "资料标题不能超过200字")
    private String title;

    /** 外链URL（仅允许 http/https） */
    @NotBlank(message = "外链URL不能为空")
    @Size(max = 1024, message = "外链URL长度不能超过1024字符")
    private String url;

    /** 来源平台（留空时自动识别） */
    private String platform;

    /** 视频空降时间戳（秒） */
    private Integer startSeconds;

    /** 知识要点摘要（可手动填写或由抓取/AI生成） */
    @Size(max = 4000, message = "摘要长度不能超过4000字")
    private String extractedSummary;

    /** 可见范围：PUBLIC / PRIVATE（普通用户固定为 PRIVATE） */
    private String scope;

    /** 排序号（升序） */
    private Integer sortOrder;

    /** 是否在保存时自动抓取标题与摘要 */
    private Boolean autoFetchSummary;
}
