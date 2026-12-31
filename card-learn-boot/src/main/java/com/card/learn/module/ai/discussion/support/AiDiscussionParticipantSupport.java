package com.card.learn.module.ai.discussion.support;

import com.card.learn.module.ai.discussion.model.dto.DiscussionParticipantDTO;
import com.card.learn.module.ai.model.dto.AiAdvancedPolicyDTO;
import com.card.learn.module.content.model.entity.BizCard;
import com.card.learn.module.content.service.IBizCardService;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.util.ArrayList;
import java.util.List;

/**
 * 多 AI 圆桌参与者解析、序列化与上下文拼装支撑
 */
public final class AiDiscussionParticipantSupport {

    private AiDiscussionParticipantSupport() {
    }

    public static List<DiscussionParticipantDTO> resolveParticipants(
            List<DiscussionParticipantDTO> requested,
            String scriptCode,
            AiAdvancedPolicyDTO.DiscussionPolicy policy) {
        List<DiscussionParticipantDTO> result = new ArrayList<DiscussionParticipantDTO>();
        if (requested != null && !requested.isEmpty()) {
            for (DiscussionParticipantDTO p : requested) {
                if (p == null || p.getName() == null || p.getName().trim().isEmpty()) {
                    continue;
                }
                DiscussionParticipantDTO copy = new DiscussionParticipantDTO();
                copy.setName(p.getName().trim());
                copy.setRoleKey(p.getRoleKey() == null ? "AGENT" : p.getRoleKey().trim());
                copy.setPersonaPrompt(p.getPersonaPrompt() == null ? "" : p.getPersonaPrompt().trim());
                copy.setProfileId(p.getProfileId());
                copy.setModelLabel(p.getModelLabel());
                result.add(copy);
            }
            if (!result.isEmpty()) {
                return result;
            }
        }
        if (policy.getScripts() != null) {
            AiAdvancedPolicyDTO.DiscussionScriptItem matched = null;
            for (AiAdvancedPolicyDTO.DiscussionScriptItem s : policy.getScripts()) {
                if (s != null && scriptCode.equalsIgnoreCase(s.getCode())) {
                    matched = s;
                    break;
                }
            }
            if (matched == null && !policy.getScripts().isEmpty()) {
                matched = policy.getScripts().get(0);
            }
            if (matched != null && matched.getRoles() != null) {
                for (AiAdvancedPolicyDTO.DiscussionRoleTemplate r : matched.getRoles()) {
                    DiscussionParticipantDTO dto = new DiscussionParticipantDTO();
                    dto.setName(r.getName());
                    dto.setRoleKey(r.getRoleKey());
                    dto.setPersonaPrompt(r.getPersonaPrompt());
                    dto.setProfileId(r.getDefaultProfileId());
                    result.add(dto);
                }
            }
        }
        return result;
    }

    public static String loadCardContext(IBizCardService cardService, Long cardId) {
        if (cardId == null) {
            return "";
        }
        BizCard card = cardService.getById(cardId);
        if (card == null) {
            return "";
        }
        StringBuilder sb = new StringBuilder();
        if (card.getFrontContent() != null && !card.getFrontContent().trim().isEmpty()) {
            sb.append("正面问题：").append(card.getFrontContent().trim()).append("\n");
        }
        if (card.getBackContent() != null && !card.getBackContent().trim().isEmpty()) {
            sb.append("参考答案：").append(card.getBackContent().trim());
        }
        return sb.toString();
    }

    public static String serializeParticipants(ObjectMapper objectMapper, List<DiscussionParticipantDTO> list) {
        try {
            return objectMapper.writeValueAsString(list);
        } catch (Exception e) {
            return "[]";
        }
    }

    public static List<DiscussionParticipantDTO> parseParticipants(ObjectMapper objectMapper, String json) {
        if (json == null || json.trim().isEmpty()) {
            return new ArrayList<DiscussionParticipantDTO>();
        }
        try {
            List<DiscussionParticipantDTO> list = objectMapper.readValue(
                    json, new TypeReference<List<DiscussionParticipantDTO>>() {});
            return list == null ? new ArrayList<DiscussionParticipantDTO>() : list;
        } catch (Exception e) {
            return new ArrayList<DiscussionParticipantDTO>();
        }
    }

    public static String buildTitleFromTopic(String topic) {
        String singleLine = topic.replaceAll("[\\r\\n]+", " ").trim();
        return singleLine.length() > 36 ? singleLine.substring(0, 36) + "..." : singleLine;
    }
}
