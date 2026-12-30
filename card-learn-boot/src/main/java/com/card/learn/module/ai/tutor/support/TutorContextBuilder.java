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
        return buildRecentTurns(historyAsc, currentUserContent, MAX_TURNS);
    }

    /**
     * v7.0 可配窗口轮次装配器：支持管理端动态调整 L1 热上下文窗口轮数（4-30 轮）
     */
    public List<LlmChatRequest.Message> buildRecentTurns(List<BizAiTutorMessage> historyAsc,
                                                         String currentUserContent,
                                                         int maxTurns) {
        int safeTurns = Math.max(1, Math.min(30, maxTurns));
        int maxMessages = safeTurns * 2 - 1;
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
        int from = Math.max(0, all.size() - maxMessages);
        while (from < all.size() && !"user".equals(all.get(from).getRole())) {
            from++;
        }
        return new ArrayList<LlmChatRequest.Message>(all.subList(from, all.size()));
    }

    /**
     * 构建完整 LLM 请求：system 提示 + 最近 10 轮上下文（保留旧签名兼容单测）
     */
    public LlmChatRequest buildRequest(LlmRuntimeConfig config, String systemPrompt,
                                       List<BizAiTutorMessage> historyAsc, String currentUserContent) {
        return buildRequest(config, systemPrompt, null, historyAsc, currentUserContent, MAX_TURNS, null, Boolean.FALSE);
    }

    /**
     * v7.0 三级上下文请求装配器：System(含L3学情/RAG) + L2 滚动压缩摘要 + L1 近期热窗口
     */
    public LlmChatRequest buildRequest(LlmRuntimeConfig config,
                                       String systemPrompt,
                                       String summaryText,
                                       List<BizAiTutorMessage> historyAsc,
                                       String currentUserContent,
                                       int windowTurns,
                                       Double temperature,
                                       Boolean stream) {
        List<LlmChatRequest.Message> messages = new ArrayList<LlmChatRequest.Message>();
        StringBuilder sys = new StringBuilder();
        if (systemPrompt != null && !systemPrompt.trim().isEmpty()) {
            sys.append(systemPrompt.trim());
        }
        if (summaryText != null && !summaryText.trim().isEmpty()) {
            if (sys.length() > 0) {
                sys.append("\n\n");
            }
            sys.append("【此前多轮对话滚动记忆摘要（L2）】\n")
                    .append(summaryText.trim())
                    .append("\n请基于以上历史共识与已暴露的薄弱点继续辅导，不要重复已经讲清的基础铺垫。");
        }
        if (sys.length() > 0) {
            messages.add(LlmChatRequest.Message.system(sys.toString()));
        }
        messages.addAll(buildRecentTurns(historyAsc, currentUserContent, windowTurns));
        return LlmChatRequest.builder()
                .model(config.getModel())
                .messages(messages)
                .temperature(temperature)
                .maxTokens(config.getMaxTokens())
                .stream(stream == null ? Boolean.FALSE : stream)
                .build();
    }

    /**
     * 提取尚未压缩且已滑出 L1 窗口的早期历史消息（供 L2 滚动摘要使用）
     */
    public List<BizAiTutorMessage> collectOverflowMessages(List<BizAiTutorMessage> historyAsc,
                                                           Long summaryUntilMsgId,
                                                           int keepRecentTurns) {
        List<BizAiTutorMessage> overflow = new ArrayList<BizAiTutorMessage>();
        if (historyAsc == null || historyAsc.isEmpty()) {
            return overflow;
        }
        int keepMessages = Math.max(2, keepRecentTurns * 2);
        int endExclusive = historyAsc.size() - keepMessages;
        if (endExclusive <= 0) {
            return overflow;
        }
        for (int i = 0; i < endExclusive; i++) {
            BizAiTutorMessage m = historyAsc.get(i);
            if (m == null || m.getContent() == null || m.getContent().trim().isEmpty()) {
                continue;
            }
            if (summaryUntilMsgId != null && m.getMessageId() != null && m.getMessageId() <= summaryUntilMsgId) {
                continue;
            }
            overflow.add(m);
        }
        return overflow;
    }

    /**
     * 构造 L2 滚动摘要压缩请求消息列表
     */
    public List<LlmChatRequest.Message> buildSummaryMessages(String existingSummary,
                                                             List<BizAiTutorMessage> newMessages) {
        List<LlmChatRequest.Message> msgs = new ArrayList<LlmChatRequest.Message>();
        msgs.add(LlmChatRequest.Message.system(
                "你是学习对话记忆压缩助手。请将既有摘要与新增对话合并压缩为不超过 320 字的中文结构化要点，"
                        + "保留 4 项关键信息：1) 已探讨的核心知识点；2) 学习者已经掌握的部分；"
                        + "3) 暴露的困惑/易错点；4) 待继续深入的问题。直接输出精炼要点，不要寒暄。"));
        StringBuilder userPrompt = new StringBuilder();
        if (existingSummary != null && !existingSummary.trim().isEmpty()) {
            userPrompt.append("【既有摘要】\n").append(existingSummary.trim()).append("\n\n");
        }
        userPrompt.append("【新增对话片段】\n");
        if (newMessages != null) {
            for (BizAiTutorMessage m : newMessages) {
                if (m == null || m.getContent() == null) {
                    continue;
                }
                String label = "user".equalsIgnoreCase(m.getRole()) ? "学习者" : "AI私教";
                String snippet = m.getContent().trim();
                if (snippet.length() > 400) {
                    snippet = snippet.substring(0, 400) + "...";
                }
                userPrompt.append(label).append("：").append(snippet).append("\n");
            }
        }
        msgs.add(LlmChatRequest.Message.user(userPrompt.toString()));
        return msgs;
    }
}
