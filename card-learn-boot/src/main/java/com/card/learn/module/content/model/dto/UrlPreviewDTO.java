package com.card.learn.module.content.model.dto;

import lombok.Data;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.Size;
import java.io.Serializable;

/**
 * URL 安全预览探测请求 DTO（v6.7）
 */
@Data
public class UrlPreviewDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    @NotBlank(message = "URL 不能为空")
    @Size(max = 1024, message = "URL 长度不能超过 1024 字符")
    private String url;
}
