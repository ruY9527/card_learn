package com.card.learn.module.content.model.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 卡片扩展资料展示 VO（v6.7）
 */
@Data
public class CardResourceVO implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long resourceId;

    private Long cardId;

    /** ARTICLE / VIDEO / DOC */
    private String resourceType;

    private String title;

    private String url;

    /** 拼接时间戳后的直达播放/阅读链接 */
    private String jumpUrl;

    /** 可选 Web 端内嵌播放地址（仅 B站 / YouTube 合法视频生成） */
    private String embedUrl;

    private String platform;

    private Integer startSeconds;

    private String extractedSummary;

    /** PUBLIC / PRIVATE */
    private String scope;

    private Long createBy;

    private Integer sortOrder;

    /** OK / BROKEN / UNKNOWN */
    private String linkStatus;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime lastCheckedAt;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;

    /** 当前登录用户是否可编辑/删除 */
    private Boolean editable;
}
