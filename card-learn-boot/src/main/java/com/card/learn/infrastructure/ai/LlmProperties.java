package com.card.learn.infrastructure.ai;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * LLM 运行期配置载体（对应 sys_config 中 ai.* 配置项）。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class LlmProperties {

    /** AI 功能总开关 */
    private boolean enabled;

    /** OpenAI 兼容接口地址 */
    private String baseUrl;

    /** API Key（敏感信息，禁止打印日志） */
    private String apiKey;

    /** 默认对话模型 */
    private String model;

    /** 单次请求超时（秒） */
    private int timeoutSeconds;

    /** 单次最大输出 Token */
    private int maxTokens;

    /** 普通用户每日 AI 伴学调用上限 */
    private int dailyUserQuota;
}
