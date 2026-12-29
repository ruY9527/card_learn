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

    /** 薄弱标签名最大长度 */
    public static final int MAX_TAG_NAME_LENGTH = 40;

    /**
     * 按学段生成自适应 AI 私教讲解指令（v6.0，纯函数零外部依赖，JDK 8 兼容）。
     */
    public static String buildStageInstruction(String stageCode) {
        String code = stageCode == null ? "" : stageCode.trim().toUpperCase();
        if ("MIDDLE".equals(code)) {
            return "当前学习者处于初中阶段（中考备考）。请使用通俗生动、鼓励式的语言，多结合生活类比，把概念拆解成基础易懂的小步骤。";
        }
        if ("HIGH".equals(code)) {
            return "当前学习者处于高中阶段（高考备考）。请聚焦核心考点、公式适用条件与典型解题套路，主动提示高频易错陷阱。";
        }
        if ("COLLEGE".equals(code)) {
            return "当前学习者处于大学阶段（期末/四六级/高数等）。请保持概念严谨性，重视逻辑推导、典型例题与知识迁移。";
        }
        if ("CERT".equals(code)) {
            return "当前学习者处于职业资格考证阶段。请紧扣考纲标准、法规条文与实务判断要点，帮助快速抓住得分关键词。";
        }
        if ("GENERAL".equals(code)) {
            return "当前学习者正在进行通用知识与技能学习。请保持结构清晰、循序渐进，多结合实用场景举例说明。";
        }
        return "当前学习者处于考研冲刺阶段。请深入底层原理、易混概念对比与真题命题视角，帮助建立完整知识体系。";
    }

    /**
     * 构造 AI 薄弱标签特训的开场引导消息（v4.8，纯函数零外部依赖）。
     */
    public static String buildWeakTagStarterMessage(String tagName, Integer weakCount, Double masteryRatePercent) {
        String safeTag = (tagName == null || tagName.trim().isEmpty()) ? "当前薄弱考点" : tagName.trim();
        if (safeTag.length() > MAX_TAG_NAME_LENGTH) {
            safeTag = safeTag.substring(0, MAX_TAG_NAME_LENGTH);
        }
        int safeWeak = (weakCount == null || weakCount < 0) ? 0 : weakCount;
        double safeRate = masteryRatePercent == null ? 0.0 : Math.max(0.0, Math.min(100.0, masteryRatePercent));
        return String.format(
                "请围绕薄弱标签「%s」（当前薄弱卡片 %d 张，掌握率 %.1f%%）开启苏格拉底式特训："
                        + "先用 1 道核心概念追问检测我的理解，再结合易错点逐步拆解。",
                safeTag, safeWeak, safeRate);
    }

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
