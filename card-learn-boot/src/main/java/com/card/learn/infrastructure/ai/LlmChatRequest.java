package com.card.learn.infrastructure.ai;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.ArrayList;
import java.util.List;

/**
 * OpenAI 兼容 /chat/completions 请求体
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class LlmChatRequest {

    /** 模型名称 */
    private String model;

    /** 消息列表 */
    private List<Message> messages;

    /** 采样温度 */
    private Double temperature;

    /** 最大输出 Token */
    @JsonProperty("max_tokens")
    private Integer maxTokens;

    /** 是否为流式（当前统一非流式） */
    private Boolean stream;

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class Message {

        /** system / user / assistant */
        private String role;

        /** 消息文本 */
        private String content;

        public static Message system(String content) {
            return new Message("system", content);
        }

        public static Message user(String content) {
            return new Message("user", content);
        }
    }

    /**
     * 便捷构造单轮对话请求
     */
    public static LlmChatRequest of(String model, String systemPrompt, String userPrompt, Integer maxTokens) {
        List<Message> messages = new ArrayList<>();
        if (systemPrompt != null) {
            messages.add(Message.system(systemPrompt));
        }
        messages.add(Message.user(userPrompt));
        return LlmChatRequest.builder()
                .model(model)
                .messages(messages)
                .maxTokens(maxTokens)
                .stream(Boolean.FALSE)
                .build();
    }
}
