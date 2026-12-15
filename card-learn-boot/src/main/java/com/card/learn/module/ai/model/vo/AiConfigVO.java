package com.card.learn.module.ai.model.vo;

import lombok.Data;

import java.io.Serializable;

/**
 * AI 配置视图对象（apiKey 始终为脱敏值）
 */
@Data
public class AiConfigVO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** AI 功能总开关 */
    private Boolean enabled;

    /** OpenAI 兼容接口地址 */
    private String baseUrl;

    /** 脱敏后的 API Key（如 sk-****1234） */
    private String apiKey;

    /** 是否已配置 API Key */
    private Boolean apiKeyConfigured;

    /** 默认模型 */
    private String model;

    /** 超时秒数 */
    private Integer timeoutSeconds;

    /** 最大输出 Token */
    private Integer maxTokens;

    /** 每日用户配额 */
    private Integer dailyUserQuota;
}
