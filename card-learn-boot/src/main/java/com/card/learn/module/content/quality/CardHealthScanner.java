package com.card.learn.module.content.quality;

import com.card.learn.common.constant.CardIssueType;
import com.card.learn.common.constant.CardType;
import com.card.learn.module.content.model.entity.BizCard;
import com.card.learn.module.content.transfer.CardBatchImportSupport;
import com.card.learn.module.content.util.ClozeSyntaxUtil;
import lombok.AllArgsConstructor;
import lombok.Data;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * 存量题库健康度规则扫描引擎（v1.7，纯规则无 Spring 依赖，毫秒级扫描）
 */
public final class CardHealthScanner {

    private static final int MIN_FRONT_LEN = 4;
    private static final int MIN_BACK_LEN = 10;
    private static final int MAX_BACK_LEN = 2000;
    private static final Pattern OCR_GARBLED_PATTERN = Pattern.compile(
            "[\uFFFD\\x00-\\x08\\x0B\\x0C\\x0E-\\x1F]|([~^`|]{3,})");

    private CardHealthScanner() {
    }

    @Data
    @AllArgsConstructor
    public static class DetectedIssue {
        private BizCard card;
        private CardIssueType issueType;
        private String detail;
        private List<Long> duplicateCardIds;
    }

    @Data
    public static class ScanSummary {
        private int totalCards;
        private int healthyCards;
        private int healthScore;
        private Map<String, Integer> issueCounts = new LinkedHashMap<String, Integer>();
        private List<DetectedIssue> issues = new ArrayList<DetectedIssue>();
    }

    public static ScanSummary scan(List<BizCard> cards) {
        ScanSummary summary = new ScanSummary();
        for (CardIssueType t : CardIssueType.values()) {
            summary.getIssueCounts().put(t.getCode(), 0);
        }
        if (cards == null || cards.isEmpty()) {
            summary.setTotalCards(0);
            summary.setHealthyCards(0);
            summary.setHealthScore(100);
            return summary;
        }

        // 先按 (subjectId + 规范化正面指纹) 聚合检测重复卡
        Map<String, List<Long>> fpGroups = new HashMap<String, List<Long>>();
        for (BizCard card : cards) {
            String key = (card.getSubjectId() == null ? "0" : card.getSubjectId())
                    + "::" + CardBatchImportSupport.fingerprintFront(card.getFrontContent());
            List<Long> ids = fpGroups.get(key);
            if (ids == null) {
                ids = new ArrayList<Long>();
                fpGroups.put(key, ids);
            }
            ids.add(card.getCardId());
        }

        int healthy = 0;
        for (BizCard card : cards) {
            boolean hasBlockingIssue = false;
            String front = card.getFrontContent() == null ? "" : card.getFrontContent().trim();
            String back = card.getBackContent() == null ? "" : card.getBackContent().trim();

            if (isGarbled(front) || isGarbled(back)) {
                addIssue(summary, card, CardIssueType.GARBLED_TEXT, "正反面包含乱码字符或异常OCR符号串", null);
                hasBlockingIssue = true;
            }
            if (front.length() < MIN_FRONT_LEN || back.length() < MIN_BACK_LEN) {
                addIssue(summary, card, CardIssueType.CONTENT_TOO_SHORT,
                        "正面(" + front.length() + "字)或反面(" + back.length() + "字)过短", null);
                hasBlockingIssue = true;
            }
            if (back.length() > MAX_BACK_LEN) {
                addIssue(summary, card, CardIssueType.CONTENT_TOO_LONG,
                        "反面长度(" + back.length() + "字)超过 " + MAX_BACK_LEN + " 字建议拆分", null);
                hasBlockingIssue = true;
            }
            if (hasBrokenLatex(front) || hasBrokenLatex(back)) {
                addIssue(summary, card, CardIssueType.BROKEN_LATEX, "检测到未成对闭合的 $ 或 $$ 公式定界符", null);
                hasBlockingIssue = true;
            }
            if (CardType.CLOZE.getCode().equalsIgnoreCase(card.getCardType())) {
                try {
                    ClozeSyntaxUtil.validateClozeContent(front, card.getCardType());
                } catch (Exception e) {
                    addIssue(summary, card, CardIssueType.INVALID_CLOZE, e.getMessage(), null);
                    hasBlockingIssue = true;
                }
            }
            String fpKey = (card.getSubjectId() == null ? "0" : card.getSubjectId())
                    + "::" + CardBatchImportSupport.fingerprintFront(front);
            List<Long> sameIds = fpGroups.get(fpKey);
            if (sameIds != null && sameIds.size() > 1) {
                addIssue(summary, card, CardIssueType.DUPLICATE_FRONT,
                        "同科目下存在 " + sameIds.size() + " 张相同正面标题的重复卡", sameIds);
                hasBlockingIssue = true;
            }
            if (card.getChapterId() == null) {
                addIssue(summary, card, CardIssueType.MISSING_CHAPTER, "尚未绑定章节目录", null);
            }
            if (!hasBlockingIssue) {
                healthy++;
            }
        }

        summary.setTotalCards(cards.size());
        summary.setHealthyCards(healthy);
        summary.setHealthScore((int) Math.round(healthy * 100.0 / cards.size()));
        return summary;
    }

    public static boolean isGarbled(String text) {
        if (text == null || text.isEmpty()) {
            return false;
        }
        return OCR_GARBLED_PATTERN.matcher(text).find();
    }

    public static boolean hasBrokenLatex(String text) {
        if (text == null || !text.contains("$")) {
            return false;
        }
        // 去掉转义 \$
        String cleaned = text.replace("\\$", "");
        int displayCount = 0;
        int idx = 0;
        while ((idx = cleaned.indexOf("$$", idx)) >= 0) {
            displayCount++;
            idx += 2;
        }
        if (displayCount % 2 != 0) {
            return true;
        }
        String withoutDisplay = cleaned.replace("$$", "");
        int inlineCount = 0;
        for (int i = 0; i < withoutDisplay.length(); i++) {
            if (withoutDisplay.charAt(i) == '$') {
                inlineCount++;
            }
        }
        return inlineCount % 2 != 0;
    }

    private static void addIssue(ScanSummary summary, BizCard card, CardIssueType type,
                                 String detail, List<Long> dupIds) {
        summary.getIssues().add(new DetectedIssue(card, type, detail, dupIds));
        Integer prev = summary.getIssueCounts().get(type.getCode());
        summary.getIssueCounts().put(type.getCode(), (prev == null ? 0 : prev) + 1);
    }
}
