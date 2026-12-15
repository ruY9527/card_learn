package com.card.learn.module.ai.support;

import com.card.learn.common.exception.BusinessException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * 解析费曼自测 AI 批改返回的 JSON 对象，并对分数与建议掌握度做范围钳位
 */
@Component
@RequiredArgsConstructor
public class AiFeynmanResultParser {

    private final ObjectMapper objectMapper;

    @Data
    public static class FeynmanParseResult {
        private Integer score;
        private Integer accuracyScore;
        private Integer completenessScore;
        private String feedbackMarkdown;
        private Integer suggestedStatus;
    }

    /**
     * 解析批改结果；无法解析为 JSON 对象时抛出 BusinessException
     */
    public FeynmanParseResult parse(String raw) {
        if (raw == null || raw.trim().isEmpty()) {
            throw new BusinessException("AI 批改结果为空");
        }
        String json = extractJsonObject(raw);
        if (json == null) {
            throw new BusinessException("AI 批改结果不是有效的 JSON");
        }
        try {
            JsonNode root = objectMapper.readTree(json);
            if (root == null || !root.isObject()) {
                throw new BusinessException("AI 批改结果不是有效的 JSON 对象");
            }
            FeynmanParseResult result = new FeynmanParseResult();
            Integer accuracy = readInt(root.get("accuracyScore"));
            Integer completeness = readInt(root.get("completenessScore"));
            Integer score = readInt(root.get("score"));
            if (score == null && accuracy != null && completeness != null) {
                score = Integer.valueOf((int) Math.round(accuracy * 0.6 + completeness * 0.4));
            }
            if (score == null) {
                score = Integer.valueOf(0);
            }
            if (accuracy == null) {
                accuracy = score;
            }
            if (completeness == null) {
                completeness = score;
            }
            result.setScore(clampScore(score));
            result.setAccuracyScore(clampScore(accuracy));
            result.setCompletenessScore(clampScore(completeness));

            Integer status = readInt(root.get("suggestedStatus"));
            if (status == null || status < 0 || status > 2) {
                status = deriveStatus(result.getScore());
            }
            result.setSuggestedStatus(status);

            JsonNode feedbackNode = root.get("feedbackMarkdown");
            String feedback = feedbackNode == null || feedbackNode.isNull() ? "" : feedbackNode.asText("");
            if (feedback.trim().isEmpty()) {
                feedback = "## 批改反馈\n\nAI 未返回详细反馈，建议对照标准答案再复习一遍。";
            }
            result.setFeedbackMarkdown(feedback.trim());
            return result;
        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            throw new BusinessException("AI 批改结果解析失败");
        }
    }

    private String extractJsonObject(String raw) {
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
        int start = text.indexOf('{');
        int end = text.lastIndexOf('}');
        if (start < 0 || end <= start) {
            return null;
        }
        return text.substring(start, end + 1);
    }

    private Integer readInt(JsonNode node) {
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

    private int clampScore(Integer value) {
        if (value == null) {
            return 0;
        }
        if (value < 0) {
            return 0;
        }
        return Math.min(value, 100);
    }

    private int deriveStatus(int score) {
        if (score >= 80) {
            return 2;
        }
        if (score >= 60) {
            return 1;
        }
        return 0;
    }
}
