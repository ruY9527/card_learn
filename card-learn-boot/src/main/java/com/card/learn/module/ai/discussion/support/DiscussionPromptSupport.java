package com.card.learn.module.ai.discussion.support;

import com.card.learn.infrastructure.ai.LlmChatRequest;
import com.card.learn.module.ai.discussion.model.dto.DiscussionParticipantDTO;
import com.card.learn.module.ai.discussion.model.entity.BizAiDiscussionMessage;
import com.card.learn.module.ai.discussion.model.entity.BizAiDiscussionSession;

import java.util.ArrayList;
import java.util.List;

/**
 * v7.0 多 AI 自主协同对话视角映射与 Prompt 构造器（纯函数，无外部依赖，便于单测）
 * <p>核心机制：多 AI 共享同一讨论轨迹，但在向第 k 个 AI 发起请求时：
 * - 当前发言 AI 自身的历史发言映射为 role = "assistant"；
 * - 学习者及其他 AI 的历史发言统一映射为 role = "user"，并显式标注 [发言者名称(角色/模型)]: 内容，
 *   让多个异构大模型真正理解彼此观点、形成有针对性的追问、辩论与补充，而非自说自话。</p>
 */
public final class DiscussionPromptSupport {

    private static final int MAX_HISTORY_MESSAGES = 24;

    private DiscussionPromptSupport() {
    }

    /**
     * 为当前轮到发言的 AI 构造多角色视角上下文消息列表
     */
    public static List<LlmChatRequest.Message> buildSpeakerMessages(
            BizAiDiscussionSession session,
            List<DiscussionParticipantDTO> participants,
            DiscussionParticipantDTO currentSpeaker,
            List<BizAiDiscussionMessage> historyAsc,
            String cardContext,
            int roundNo) {
        List<LlmChatRequest.Message> messages = new ArrayList<LlmChatRequest.Message>();

        StringBuilder sys = new StringBuilder();
        sys.append("你正在参与「Card Learn 多 AI 自主学习圆桌」。\n");
        sys.append("你的身份是：【").append(safe(currentSpeaker.getName(), "AI 助教")).append("】");
        if (currentSpeaker.getRoleKey() != null && !currentSpeaker.getRoleKey().trim().isEmpty()) {
            sys.append("（角色代号：").append(currentSpeaker.getRoleKey().trim()).append("）");
        }
        sys.append("。\n");
        if (currentSpeaker.getPersonaPrompt() != null && !currentSpeaker.getPersonaPrompt().trim().isEmpty()) {
            sys.append("【你的角色人设与任务】\n").append(currentSpeaker.getPersonaPrompt().trim()).append("\n");
        }
        sys.append("【本场讨论其他席位】\n");
        if (participants != null) {
            for (DiscussionParticipantDTO p : participants) {
                if (p == null) {
                    continue;
                }
                sys.append("- ").append(safe(p.getName(), "AI"))
                        .append(p.getRoleKey() != null ? " (" + p.getRoleKey() + ")" : "");
                if (p == currentSpeaker || (p.getName() != null && p.getName().equals(currentSpeaker.getName()))) {
                    sys.append(" [当前发言]");
                }
                sys.append("\n");
            }
        }
        sys.append("【发言规范】\n")
                .append("1. 当前处于第 ").append(roundNo).append(" / ")
                .append(session.getMaxRounds() == null ? 3 : session.getMaxRounds()).append(" 轮讨论；\n")
                .append("2. 请直接回应讨论议题以及前一位发言者或学习者的最新观点，明确指出赞同点、补充点或质疑点，严禁泛泛而谈或重复他人原话；\n")
                .append("3. 发言控制在 180~380 字以内，使用清晰的 Markdown 列表或加粗突出核心考点；\n")
                .append("4. 不要在开头自报角色标签（系统界面会自动展示你的名牌）。");

        messages.add(LlmChatRequest.Message.system(sys.toString()));

        StringBuilder opening = new StringBuilder();
        opening.append("【本次圆桌讨论议题】\n").append(safe(session.getTopic(), session.getTitle()));
        if (cardContext != null && !cardContext.trim().isEmpty()) {
            opening.append("\n\n【关联知识卡片参考】\n").append(cardContext.trim());
        }
        messages.add(LlmChatRequest.Message.user(opening.toString()));

        if (historyAsc != null && !historyAsc.isEmpty()) {
            int start = Math.max(0, historyAsc.size() - MAX_HISTORY_MESSAGES);
            for (int i = start; i < historyAsc.size(); i++) {
                BizAiDiscussionMessage msg = historyAsc.get(i);
                if (msg == null || msg.getContent() == null || msg.getContent().trim().isEmpty()) {
                    continue;
                }
                if ("SUMMARY".equalsIgnoreCase(msg.getSpeakerType())) {
                    continue;
                }
                boolean isSelf = "AGENT".equalsIgnoreCase(msg.getSpeakerType())
                        && currentSpeaker.getName() != null
                        && currentSpeaker.getName().equals(msg.getSpeakerName())
                        && (currentSpeaker.getRoleKey() == null
                        || currentSpeaker.getRoleKey().equalsIgnoreCase(msg.getSpeakerRole()));
                if (isSelf) {
                    messages.add(new LlmChatRequest.Message("assistant", msg.getContent().trim()));
                } else {
                    String tag = formatAttribution(msg);
                    messages.add(LlmChatRequest.Message.user(tag + "\n" + msg.getContent().trim()));
                }
            }
        }

        // 确保最后一条消息是 user 指令，避免部分 OpenAI 兼容端点拒绝连续 assistant 或以 assistant 结尾
        LlmChatRequest.Message tail = messages.get(messages.size() - 1);
        if ("assistant".equals(tail.getRole())) {
            messages.add(LlmChatRequest.Message.user("现在再次轮到你补充或回应，请继续推进讨论。"));
        }
        return messages;
    }

    /**
     * 构造全圆桌精讲总结请求消息
     */
    public static List<LlmChatRequest.Message> buildSummaryMessages(
            BizAiDiscussionSession session,
            List<BizAiDiscussionMessage> historyAsc) {
        List<LlmChatRequest.Message> messages = new ArrayList<LlmChatRequest.Message>();
        messages.add(LlmChatRequest.Message.system(
                "你是资深学科教研总结官。请将以下多 AI 协同圆桌的讨论记录整理为一份高密度的结构化精讲笔记（Markdown 格式），"
                        + "包含：1) 核心结论共识；2) 关键分歧与易错辨析；3) 记忆锚点与口诀；4) 考场避坑清单。"));
        messages.add(LlmChatRequest.Message.user(formatTranscript(session, historyAsc)));
        return messages;
    }

    /**
     * 构造从圆桌讨论提炼复习闪卡 JSON 数组的请求消息
     */
    public static List<LlmChatRequest.Message> buildExtractCardsMessages(
            BizAiDiscussionSession session,
            List<BizAiDiscussionMessage> historyAsc,
            int maxCards) {
        int safeCount = Math.max(1, Math.min(8, maxCards));
        List<LlmChatRequest.Message> messages = new ArrayList<LlmChatRequest.Message>();
        messages.add(LlmChatRequest.Message.system(
                "你是复习闪卡提炼专家。请基于给定的多 AI 讨论记录，提炼 " + safeCount + " 张高价值复习闪卡。\n"
                        + "严格输出 JSON 数组，不要输出多余说明文字，每张卡片格式如下：\n"
                        + "[{\"frontContent\":\"简明精准的问题/考点\",\"backContent\":\"结构化答案与避坑要点\",\"difficultyLevel\":2,\"tags\":[\"核心考点\",\"圆桌提炼\"]}]\n"
                        + "其中 difficultyLevel 取值 1(简单)/2(中等)/3(困难)。"));
        messages.add(LlmChatRequest.Message.user(formatTranscript(session, historyAsc)));
        return messages;
    }

    public static String formatTranscript(BizAiDiscussionSession session, List<BizAiDiscussionMessage> historyAsc) {
        StringBuilder sb = new StringBuilder();
        sb.append("【议题】").append(safe(session.getTopic(), session.getTitle())).append("\n\n");
        if (historyAsc != null) {
            for (BizAiDiscussionMessage m : historyAsc) {
                if (m == null || m.getContent() == null || m.getContent().trim().isEmpty()) {
                    continue;
                }
                if ("SUMMARY".equalsIgnoreCase(m.getSpeakerType())) {
                    continue;
                }
                sb.append(formatAttribution(m)).append("\n").append(m.getContent().trim()).append("\n\n");
            }
        }
        return sb.toString();
    }

    private static String formatAttribution(BizAiDiscussionMessage msg) {
        if ("USER".equalsIgnoreCase(msg.getSpeakerType())) {
            return "[学习者插话]:";
        }
        String name = safe(msg.getSpeakerName(), "AI");
        String model = msg.getModelName() != null && !msg.getModelName().trim().isEmpty()
                ? " / " + msg.getModelName().trim() : "";
        return "[" + name + model + " 第" + (msg.getRoundNo() == null ? 1 : msg.getRoundNo()) + "轮发言]:";
    }

    private static String safe(String val, String fallback) {
        return (val == null || val.trim().isEmpty()) ? fallback : val.trim();
    }
}
