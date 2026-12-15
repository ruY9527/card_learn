package com.card.learn.module.ai.model.dto;

import lombok.Data;

import java.io.Serializable;

/**
 * AI 配置更新请求 DTO（apiKey 为空表示保留原 Key）
 */
@Data
public class AiConfigUpdateDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** AI 功能总开关 */
    private Boolean enabled;

    /** OpenAI 兼容接口地址 */
    private String baseUrl;

    /** API Key（留空/不传表示保留原值） */
    private String apiKey;

    /** 默认模型 */
    private String model;

    /** 请求超时秒数 */
    private Integer timeoutSeconds;

    /** 最大输出 Token */
    private Integer maxTokens;

    /** 每日用户配额 */
    private Integer dailyUserQuota;
}
