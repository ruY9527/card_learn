package com.card.learn.infrastructure.ai;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * LLM 运行时不可变快照：由动态配置服务构建后传给 OpenAiCompatibleClient。
 * 内置 API Key 脱敏方法，确保密钥不会以明文返回给前端或写入日志。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class LlmRuntimeConfig {

    /** AI 功能总开关 */
    private boolean enabled;

    /** OpenAI 兼容接口地址 */
    private String baseUrl;

    /** API Key */
    private String apiKey;

    /** 模型名称 */
    private String model;

    /** 请求超时时长（秒） */
    private int timeoutSeconds;

    /** 最大输出 Token */
    private int maxTokens;

    /** 每日用户配额 */
    private int dailyUserQuota;

    /**
     * 从 LlmProperties 构建运行时快照，对空值补齐默认值
     */
    public static LlmRuntimeConfig from(LlmProperties properties) {
        LlmProperties source = properties == null ? new LlmProperties() : properties;
        return LlmRuntimeConfig.builder()
                .enabled(source.isEnabled())
                .baseUrl(source.getBaseUrl())
                .apiKey(source.getApiKey())
                .model(source.getModel())
                .timeoutSeconds(source.getTimeoutSeconds())
                .maxTokens(source.getMaxTokens())
                .dailyUserQuota(source.getDailyUserQuota())
                .build();
    }

    /**
     * 是否具备真实调用条件（开关开启、地址与密钥均非空）
     */
    public boolean isConfigured() {
        return enabled
                && baseUrl != null && !baseUrl.trim().isEmpty()
                && apiKey != null && !apiKey.trim().isEmpty();
    }

    /**
     * 脱敏后的 API Key（如 sk-****1234）
     */
    public String getMaskedApiKey() {
        return maskApiKey(apiKey);
    }

    /**
     * API Key 脱敏工具：长度足够时保留前 3 位与后 4 位，中间固定 ****
     */
    public static String maskApiKey(String rawKey) {
        if (rawKey == null || rawKey.trim().isEmpty()) {
            return "";
        }
        String key = rawKey.trim();
        if (key.length() <= 8) {
            return "****";
        }
        return key.substring(0, 3) + "****" + key.substring(key.length() - 4);
    }
}
