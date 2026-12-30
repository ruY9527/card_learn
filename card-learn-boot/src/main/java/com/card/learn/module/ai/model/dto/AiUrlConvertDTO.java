package com.card.learn.module.ai.model.dto;

import lombok.Data;

import javax.validation.constraints.Max;
import javax.validation.constraints.Min;
import javax.validation.constraints.NotBlank;
import javax.validation.constraints.Size;
import java.io.Serializable;

/**
 * 基于文章/视频 URL 直接智能抽卡请求 DTO（v6.7）
 */
@Data
public class AiUrlConvertDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    @NotBlank(message = "外链 URL 不能为空")
    @Size(max = 1024, message = "URL 长度不能超过 1024 字符")
    private String url;

    /** 可选覆盖标题 */
    @Size(max = 200, message = "标题长度不能超过 200 字")
    private String title;

    /** 可选类型：ARTICLE / VIDEO / DOC */
    private String resourceType;

    /** 视频空降时间戳（秒） */
    private Integer startSeconds;

    /** 可选补充文本（视频字幕、关键笔记或反爬页面正文粘贴） */
    @Size(max = 18000, message = "补充内容不能超过 18000 字")
    private String supplementText;

    @Min(value = 1, message = "抽卡数量下限为 1")
    @Max(value = 30, message = "单次最多抽取 30 张卡片")
    private Integer maxCards = 10;

    /** LLM（大模型两阶段抽取）/ RULE（本地规则解析） */
    private String mode = "LLM";
}
