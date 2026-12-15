package com.card.learn.infrastructure.ai;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * OpenAI 兼容 /chat/completions 响应（已解析出正文与 Token 用量）
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class LlmChatResponse {

    /** 模型回复正文 */
    private String content;

    /** 响应中标注的模型名称 */
    private String model;

    /** 输入 Token 数 */
    private int promptTokens;

    /** 输出 Token 数 */
    private int completionTokens;

    /** 总 Token 数 */
    private int totalTokens;
}
