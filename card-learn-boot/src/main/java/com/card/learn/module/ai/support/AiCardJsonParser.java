package com.card.learn.module.ai.support;

import com.card.learn.common.exception.BusinessException;
import com.card.learn.module.ai.model.dto.AiCardDTO;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * 解析 LLM 返回的卡片 JSON 数组，容错处理代码块包裹、前后解释性文字与字段类型偏差
 */
@Component
@RequiredArgsConstructor
public class AiCardJsonParser {

    private final ObjectMapper objectMapper;

    /**
     * 解析卡片 JSON 数组；若无法解析为数组则抛出 BusinessException
     */
    public List<AiCardDTO> parseCards(String raw) {
        if (raw == null || raw.trim().isEmpty()) {
            return new ArrayList<>();
        }
        String json = extractJsonArray(raw);
        if (json == null) {
            throw new BusinessException("AI 返回的卡片内容不是有效的 JSON 数组");
        }
        try {
            JsonNode root = objectMapper.readTree(json);
            if (root == null || !root.isArray()) {
                throw new BusinessException("AI 返回的卡片内容不是有效的 JSON 数组");
            }
            List<AiCardDTO> cards = new ArrayList<>();
            for (JsonNode node : root) {
                if (node == null || !node.isObject()) {
                    continue;
                }
                AiCardDTO card = new AiCardDTO();
                card.setFrontContent(readText(node.get("frontContent")));
                card.setBackContent(readText(node.get("backContent")));
                card.setDifficultyLevel(readInteger(node.get("difficultyLevel")));
                card.setTags(readTags(node.get("tags")));
                cards.add(card);
            }
            return cards;
        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            throw new BusinessException("AI 返回的卡片 JSON 解析失败");
        }
    }

    /**
     * 从可能包含代码块或解释性文字的文本中提取 JSON 数组片段
     */
    public String extractJsonArray(String raw) {
        if (raw == null) {
            return null;
        }
        String text = raw.trim();
        if (text.startsWith("```")) {
            int firstLineEnd = text.indexOf('\n');
            if (firstLineEnd > 0) {
                text = text.substring(firstLineEnd + 1);
            }
            if (text.endsWith("```")) {
                text = text.substring(0, text.length() - 3);
            }
            text = text.trim();
        }
        int start = text.indexOf('[');
        int end = text.lastIndexOf(']');
        if (start < 0 || end <= start) {
            return null;
        }
        return text.substring(start, end + 1);
    }

    private String readText(JsonNode node) {
        if (node == null || node.isNull()) {
            return "";
        }
        return node.asText("");
    }

    private Integer readInteger(JsonNode node) {
        if (node == null || node.isNull()) {
            return null;
        }
        if (node.isNumber()) {
            return Integer.valueOf(node.asInt());
        }
        if (node.isTextual()) {
            try {
                return Integer.valueOf(node.asText().trim());
            } catch (NumberFormatException e) {
                return null;
            }
        }
        return null;
    }

    private List<String> readTags(JsonNode node) {
        List<String> tags = new ArrayList<>();
        if (node == null || node.isNull()) {
            return tags;
        }
        if (node.isArray()) {
            for (JsonNode item : node) {
                if (item != null && !item.isNull()) {
                    String tag = item.asText("").trim();
                    if (!tag.isEmpty()) {
                        tags.add(tag);
                    }
                }
            }
            return tags;
        }
        if (node.isTextual()) {
            String[] parts = node.asText().split("[,，、]");
            for (String part : parts) {
                String tag = part.trim();
                if (!tag.isEmpty()) {
                    tags.add(tag);
                }
            }
        }
        return tags;
    }
}
