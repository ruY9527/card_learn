package com.card.learn.module.ai.support;

import com.card.learn.module.ai.model.entity.BizAiFeynmanRecord;
import com.card.learn.module.ai.model.vo.AiCompanionVO;
import com.card.learn.module.ai.model.vo.FeynmanRecordVO;
import com.card.learn.module.content.model.entity.BizCard;

import java.util.ArrayList;
import java.util.List;

/**
 * AI 伴学文本格式化、ID 编解码与 VO 映射纯辅助类（v4.2 从 AiCompanionServiceImpl 解压）
 */
public final class AiCompanionFormatSupport {

    private static final int MAX_RELATED_BACK_LENGTH = 800;

    private AiCompanionFormatSupport() {
    }

    public static String buildRelatedCardsText(List<BizCard> related) {
        if (related == null || related.isEmpty()) {
            return "（暂无同科目关联卡片，请基于学科常识与最易混淆的相关概念进行对比）\n";
        }
        StringBuilder builder = new StringBuilder();
        int index = 1;
        for (BizCard card : related) {
            builder.append("【关联卡片").append(index).append("】\n")
                    .append("问题：").append(nullSafe(card.getFrontContent())).append("\n")
                    .append("答案：").append(truncate(nullSafe(card.getBackContent()), MAX_RELATED_BACK_LENGTH))
                    .append("\n");
            index++;
        }
        return builder.toString();
    }

    public static List<Long> extractIds(List<BizCard> related) {
        List<Long> ids = new ArrayList<Long>();
        if (related == null) {
            return ids;
        }
        for (BizCard card : related) {
            if (card != null && card.getCardId() != null) {
                ids.add(card.getCardId());
            }
        }
        return ids;
    }

    public static String joinIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return null;
        }
        StringBuilder builder = new StringBuilder();
        for (int i = 0; i < ids.size(); i++) {
            if (i > 0) {
                builder.append(',');
            }
            builder.append(ids.get(i));
        }
        return builder.toString();
    }

    public static List<Long> parseIds(String raw) {
        List<Long> ids = new ArrayList<Long>();
        if (raw == null || raw.trim().isEmpty()) {
            return ids;
        }
        String[] parts = raw.split(",");
        for (String part : parts) {
            String trimmed = part.trim();
            if (trimmed.isEmpty()) {
                continue;
            }
            try {
                ids.add(Long.valueOf(trimmed));
            } catch (NumberFormatException ignored) {
                // 忽略非法ID片段
            }
        }
        return ids;
    }

    public static AiCompanionVO buildCompanionVO(Long cardId, String actionType, String markdown, String modelName,
                                                 boolean cacheHit, String contentHash, List<Long> relatedIds) {
        AiCompanionVO vo = new AiCompanionVO();
        vo.setCardId(cardId);
        vo.setActionType(actionType);
        vo.setResultMarkdown(markdown);
        vo.setModelName(modelName);
        vo.setCacheHit(cacheHit);
        vo.setContentHash(contentHash);
        vo.setRelatedCardIds(relatedIds == null ? new ArrayList<Long>() : relatedIds);
        return vo;
    }

    public static FeynmanRecordVO toFeynmanVO(BizAiFeynmanRecord record) {
        FeynmanRecordVO vo = new FeynmanRecordVO();
        vo.setId(record.getId());
        vo.setCardId(record.getCardId());
        vo.setUserAnswer(record.getUserAnswer());
        vo.setScore(record.getScore());
        vo.setAccuracyScore(record.getAccuracyScore());
        vo.setCompletenessScore(record.getCompletenessScore());
        vo.setFeedbackMarkdown(record.getFeedbackMarkdown());
        vo.setSuggestedStatus(record.getSuggestedStatus());
        vo.setCreateTime(record.getCreateTime());
        return vo;
    }

    private static String nullSafe(String value) {
        return value == null ? "" : value;
    }

    private static String truncate(String value, int maxLength) {
        if (value.length() <= maxLength) {
            return value;
        }
        return value.substring(0, maxLength) + "...";
    }
}
