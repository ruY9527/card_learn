package com.card.learn.module.ai.tutor.support;

import com.card.learn.infrastructure.ai.LlmChatRequest;
import com.card.learn.infrastructure.ai.LlmRuntimeConfig;
import com.card.learn.module.ai.tutor.model.entity.BizAiTutorMessage;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * 多轮私教上下文装配器（v3.0，纯函数无外部依赖，便于单测）
 * <p>仅保留最近 MAX_TURNS 轮（含当前追问），防止 Token 成本随会话无限增长。</p>
 */
@Component
public class TutorContextBuilder {

    /** 单会话送入 LLM 的最大对话轮次（含当前追问） */
    public static final int MAX_TURNS = 10;

    /** 每轮由一条 user + 一条 assistant 构成；含当前追问时最多 2*N - 1 条 */
    public static final int MAX_MESSAGES = MAX_TURNS * 2 - 1;

    /**
     * 组装最近若干轮对话消息（按时间正序，最后一条为当前用户追问）
     *
     * @param historyAsc 已按时间正序排列的历史消息
     * @param currentUserContent 当前用户追问
     * @return 截断后的消息列表，首条保证为 user
     */
    public List<LlmChatRequest.Message> buildRecentTurns(List<BizAiTutorMessage> historyAsc,
                                                         String currentUserContent) {
        List<LlmChatRequest.Message> all = new ArrayList<LlmChatRequest.Message>();
        if (historyAsc != null) {
            for (BizAiTutorMessage m : historyAsc) {
                if (m == null || m.getContent() == null || m.getContent().trim().isEmpty()) {
                    continue;
                }
                String role = m.getRole();
                if (!"user".equalsIgnoreCase(role) && !"assistant".equalsIgnoreCase(role)) {
                    continue;
                }
                all.add(new LlmChatRequest.Message(role.toLowerCase(), m.getContent()));
            }
        }
        if (currentUserContent != null && !currentUserContent.trim().isEmpty()) {
            all.add(LlmChatRequest.Message.user(currentUserContent));
        }
        int from = Math.max(0, all.size() - MAX_MESSAGES);
        while (from < all.size() && !"user".equals(all.get(from).getRole())) {
            from++;
        }
        return new ArrayList<LlmChatRequest.Message>(all.subList(from, all.size()));
    }

    /**
     * 构建完整 LLM 请求：system 提示 + 最近 10 轮上下文
     */
    public LlmChatRequest buildRequest(LlmRuntimeConfig config, String systemPrompt,
                                       List<BizAiTutorMessage> historyAsc, String currentUserContent) {
        List<LlmChatRequest.Message> messages = new ArrayList<LlmChatRequest.Message>();
        if (systemPrompt != null && !systemPrompt.trim().isEmpty()) {
            messages.add(LlmChatRequest.Message.system(systemPrompt));
        }
        messages.addAll(buildRecentTurns(historyAsc, currentUserContent));
        return LlmChatRequest.builder()
                .model(config.getModel())
                .messages(messages)
                .maxTokens(config.getMaxTokens())
                .stream(Boolean.FALSE)
                .build();
    }
}
