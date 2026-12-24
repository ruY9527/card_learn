package com.card.learn.module.content.transfer;

import com.card.learn.module.ai.support.ContentHashUtil;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * Obsidian YAML Frontmatter 双向增量同步纯编解码组件（v3.4）
 * <p>
 * 导出带标准 Frontmatter（cardId/subjectId/chapter/cardType/tags/contentHash）的 Markdown；
 * 解析用户回传的 Markdown 并基于 contentHash 精确分类为 CREATE / UPDATE / UNCHANGED / INVALID。
 * 纯 JDK 行解析器，无第三方 YAML 依赖；无 Spring 依赖，便于单元测试。
 */
public final class ObsidianMarkdownCodec {

    public static final String ACTION_CREATE = "CREATE";
    public static final String ACTION_UPDATE = "UPDATE";
    public static final String ACTION_UNCHANGED = "UNCHANGED";
    public static final String ACTION_INVALID = "INVALID";

    private static final String FM_DELIM = "---";
    private static final String CARD_SEPARATOR = "<!-- OBSIDIAN_CARD_SEPARATOR -->";
    private static final String FRONT_MARK = "<!-- FRONT -->";
    private static final String BACK_MARK = "<!-- BACK -->";
    private static final Pattern SEP_PATTERN = Pattern.compile(Pattern.quote(CARD_SEPARATOR));

    private ObsidianMarkdownCodec() {
    }

    /** 导出源卡片（编解码层输入，与 entity 解耦便于单测） */
    public static class SourceCard {
        private Long cardId;
        private Long subjectId;
        private String chapter;
        private String cardType;
        private List<String> tags;
        private String frontContent;
        private String backContent;

        public Long getCardId() { return cardId; }
        public void setCardId(Long cardId) { this.cardId = cardId; }
        public Long getSubjectId() { return subjectId; }
        public void setSubjectId(Long subjectId) { this.subjectId = subjectId; }
        public String getChapter() { return chapter; }
        public void setChapter(String chapter) { this.chapter = chapter; }
        public String getCardType() { return cardType; }
        public void setCardType(String cardType) { this.cardType = cardType; }
        public List<String> getTags() { return tags; }
        public void setTags(List<String> tags) { this.tags = tags; }
        public String getFrontContent() { return frontContent; }
        public void setFrontContent(String frontContent) { this.frontContent = frontContent; }
        public String getBackContent() { return backContent; }
        public void setBackContent(String backContent) { this.backContent = backContent; }
    }

    /** 解析后的单篇 Obsidian 文档 */
    public static class ObsidianDocument {
        private Long cardId;
        private Long subjectId;
        private String chapter;
        private String cardType;
        private List<String> tags = new ArrayList<String>();
        private String contentHash;
        private String frontContent;
        private String backContent;
        private String computedHash;
        private String invalidReason;

        public Long getCardId() { return cardId; }
        public void setCardId(Long cardId) { this.cardId = cardId; }
        public Long getSubjectId() { return subjectId; }
        public void setSubjectId(Long subjectId) { this.subjectId = subjectId; }
        public String getChapter() { return chapter; }
        public void setChapter(String chapter) { this.chapter = chapter; }
        public String getCardType() { return cardType; }
        public void setCardType(String cardType) { this.cardType = cardType; }
        public List<String> getTags() { return tags; }
        public void setTags(List<String> tags) { this.tags = tags; }
        public String getContentHash() { return contentHash; }
        public void setContentHash(String contentHash) { this.contentHash = contentHash; }
        public String getFrontContent() { return frontContent; }
        public void setFrontContent(String frontContent) { this.frontContent = frontContent; }
        public String getBackContent() { return backContent; }
        public void setBackContent(String backContent) { this.backContent = backContent; }
        public String getComputedHash() { return computedHash; }
        public void setComputedHash(String computedHash) { this.computedHash = computedHash; }
        public String getInvalidReason() { return invalidReason; }
        public void setInvalidReason(String invalidReason) { this.invalidReason = invalidReason; }
    }

    /** 分类结果 */
    public static class Classification {
        private final ObsidianDocument document;
        private final String action;
        private final String reason;

        public Classification(ObsidianDocument document, String action, String reason) {
            this.document = document;
            this.action = action;
            this.reason = reason;
        }

        public ObsidianDocument getDocument() { return document; }
        public String getAction() { return action; }
        public String getReason() { return reason; }
    }

    /**
     * 将卡片列表导出为带标准 YAML Frontmatter 的 Obsidian Markdown 讲义
     */
    public static String exportMarkdown(List<SourceCard> cards) {
        if (cards == null || cards.isEmpty()) {
            return "";
        }
        List<String> docs = new ArrayList<String>();
        for (SourceCard card : cards) {
            if (card == null) {
                continue;
            }
            docs.add(exportOne(card));
        }
        return join(docs, "\n\n" + CARD_SEPARATOR + "\n\n");
    }

    private static String exportOne(SourceCard card) {
        String front = stripSurroundingNewlines(card.getFrontContent());
        String back = stripSurroundingNewlines(card.getBackContent());
        String hash = ContentHashUtil.hashCard(front, back);
        StringBuilder sb = new StringBuilder();
        sb.append(FM_DELIM).append('\n');
        sb.append("cardId: ").append(card.getCardId() == null ? "" : card.getCardId()).append('\n');
        sb.append("subjectId: ").append(card.getSubjectId() == null ? "" : card.getSubjectId()).append('\n');
        sb.append("chapter: ").append(quoteYaml(card.getChapter())).append('\n');
        sb.append("cardType: ").append(quoteYaml(card.getCardType() == null ? "QA" : card.getCardType())).append('\n');
        sb.append("tags: ").append(formatTags(card.getTags())).append('\n');
        sb.append("contentHash: ").append(quoteYaml(hash)).append('\n');
        sb.append(FM_DELIM).append('\n');
        sb.append(FRONT_MARK).append('\n').append(front).append('\n');
        sb.append(BACK_MARK).append('\n').append(back);
        return sb.toString();
    }

    /**
     * 解析 Markdown 文本为文档列表；结构损坏的文档以 invalidReason 标记而非抛异常
     */
    public static List<ObsidianDocument> parse(String markdownText) {
        if (markdownText == null || markdownText.trim().isEmpty()) {
            return Collections.emptyList();
        }
        String[] chunks = SEP_PATTERN.split(markdownText);
        List<ObsidianDocument> docs = new ArrayList<ObsidianDocument>();
        for (String chunk : chunks) {
            if (chunk == null || chunk.trim().isEmpty()) {
                continue;
            }
            docs.add(parseOne(chunk));
        }
        return docs;
    }

    private static ObsidianDocument parseOne(String chunk) {
        ObsidianDocument doc = new ObsidianDocument();
        String[] lines = chunk.replace("\r\n", "\n").replace("\r", "\n").split("\n", -1);
        int i = 0;
        while (i < lines.length && lines[i].trim().isEmpty()) {
            i++;
        }
        if (i >= lines.length || !FM_DELIM.equals(lines[i].trim())) {
            doc.setInvalidReason("缺少 YAML Frontmatter 起始分隔符 ---");
            return doc;
        }
        i++;
        Map<String, String> fm = new LinkedHashMap<String, String>();
        boolean closed = false;
        while (i < lines.length) {
            String line = lines[i].trim();
            if (FM_DELIM.equals(line)) {
                closed = true;
                i++;
                break;
            }
            int colon = line.indexOf(':');
            if (colon > 0) {
                fm.put(line.substring(0, colon).trim(), line.substring(colon + 1).trim());
            }
            i++;
        }
        if (!closed) {
            doc.setInvalidReason("YAML Frontmatter 未闭合");
            return doc;
        }

        doc.setCardId(parseLong(fm.get("cardId")));
        doc.setSubjectId(parseLong(fm.get("subjectId")));
        doc.setChapter(unquoteYaml(fm.get("chapter")));
        doc.setCardType(unquoteYaml(fm.get("cardType")));
        doc.setTags(parseTags(fm.get("tags")));
        doc.setContentHash(unquoteYaml(fm.get("contentHash")));

        String front = null;
        String back = null;
        StringBuilder current = null;
        for (; i < lines.length; i++) {
            String trimmed = lines[i].trim();
            if (FRONT_MARK.equals(trimmed)) {
                current = new StringBuilder();
                continue;
            }
            if (BACK_MARK.equals(trimmed)) {
                front = current == null ? null : current.toString();
                current = new StringBuilder();
                continue;
            }
            if (current != null) {
                if (current.length() > 0) {
                    current.append('\n');
                }
                current.append(lines[i]);
            }
        }
        if (front != null) {
            front = stripSurroundingNewlines(front);
            back = stripSurroundingNewlines(current == null ? "" : current.toString());
        }
        doc.setFrontContent(front);
        doc.setBackContent(back);

        if (doc.getCardId() == null || doc.getCardId() <= 0) {
            doc.setInvalidReason("Frontmatter 缺少合法 cardId");
            return doc;
        }
        if (front == null || back == null) {
            doc.setInvalidReason("正文缺少 FRONT/BACK 标记");
            return doc;
        }
        if (doc.getContentHash() == null || doc.getContentHash().trim().isEmpty()) {
            doc.setInvalidReason("Frontmatter 缺少 contentHash");
            return doc;
        }
        String computed = ContentHashUtil.hashCard(front, back);
        doc.setComputedHash(computed);
        if (!computed.equalsIgnoreCase(doc.getContentHash().trim())) {
            doc.setInvalidReason("正文与 contentHash 不一致，请先更新 Frontmatter 摘要");
            return doc;
        }
        return doc;
    }

    /**
     * 基于 contentHash 将解析文档精确分类为 CREATE / UPDATE / UNCHANGED / INVALID
     *
     * @param existingHashMap 现有主库卡片 cardId -> contentHash 映射
     */
    public static List<Classification> classify(List<ObsidianDocument> docs,
                                                Map<Long, String> existingHashMap) {
        List<Classification> result = new ArrayList<Classification>();
        if (docs == null || docs.isEmpty()) {
            return result;
        }
        Map<Long, String> known = existingHashMap == null
                ? Collections.<Long, String>emptyMap() : existingHashMap;
        java.util.Set<Long> seenInBatch = new java.util.HashSet<Long>();
        for (ObsidianDocument doc : docs) {
            if (doc == null || doc.getInvalidReason() != null) {
                result.add(new Classification(doc, ACTION_INVALID,
                        doc == null ? "空文档" : doc.getInvalidReason()));
                continue;
            }
            Long cardId = doc.getCardId();
            if (!seenInBatch.add(cardId)) {
                result.add(new Classification(doc, ACTION_INVALID, "同一批次中 cardId 重复: " + cardId));
                continue;
            }
            if (!known.containsKey(cardId)) {
                result.add(new Classification(doc, ACTION_CREATE, "主库中不存在该 cardId，将作为新卡导入"));
                continue;
            }
            String existingHash = known.get(cardId);
            if (existingHash != null && existingHash.equalsIgnoreCase(doc.getComputedHash())) {
                result.add(new Classification(doc, ACTION_UNCHANGED, "contentHash 未变化，跳过"));
            } else {
                result.add(new Classification(doc, ACTION_UPDATE, "contentHash 已变化，待增量更新"));
            }
        }
        return result;
    }

    private static Long parseLong(String raw) {
        if (raw == null || raw.trim().isEmpty()) {
            return null;
        }
        String value = unquoteYaml(raw);
        try {
            return Long.valueOf(value);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static String quoteYaml(String raw) {
        if (raw == null) {
            return "\"\"";
        }
        return "\"" + raw.replace("\\", "\\\\").replace("\"", "\\\"")
                .replace("\r", "\\r").replace("\n", "\\n") + "\"";
    }

    private static String unquoteYaml(String raw) {
        if (raw == null) {
            return null;
        }
        String value = raw.trim();
        if (value.length() >= 2 && value.startsWith("\"") && value.endsWith("\"")) {
            String inner = value.substring(1, value.length() - 1);
            return inner.replace("\\n", "\n").replace("\\r", "\r")
                    .replace("\\\"", "\"").replace("\\\\", "\\");
        }
        if (value.length() >= 2 && value.startsWith("'") && value.endsWith("'")) {
            return value.substring(1, value.length() - 1);
        }
        return value;
    }

    private static String formatTags(List<String> tags) {
        if (tags == null || tags.isEmpty()) {
            return "[]";
        }
        List<String> parts = new ArrayList<String>();
        for (String tag : tags) {
            if (tag != null && !tag.trim().isEmpty()) {
                parts.add(quoteYaml(tag.trim()));
            }
        }
        return "[" + join(parts, ", ") + "]";
    }

    private static List<String> parseTags(String raw) {
        List<String> result = new ArrayList<String>();
        if (raw == null || raw.trim().isEmpty()) {
            return result;
        }
        String value = raw.trim();
        if (value.startsWith("[") && value.endsWith("]")) {
            value = value.substring(1, value.length() - 1);
        }
        if (value.trim().isEmpty()) {
            return result;
        }
        String[] parts = value.split(",");
        for (String part : parts) {
            String tag = unquoteYaml(part);
            if (tag != null && !tag.trim().isEmpty()) {
                result.add(tag.trim());
            }
        }
        return result;
    }

    private static String stripSurroundingNewlines(String raw) {
        if (raw == null) {
            return "";
        }
        String text = raw.replace("\r\n", "\n").replace("\r", "\n");
        int start = 0;
        int end = text.length();
        while (start < end && text.charAt(start) == '\n') {
            start++;
        }
        while (end > start && text.charAt(end - 1) == '\n') {
            end--;
        }
        return text.substring(start, end);
    }

    private static String join(List<String> parts, String sep) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < parts.size(); i++) {
            if (i > 0) {
                sb.append(sep);
            }
            sb.append(parts.get(i));
        }
        return sb.toString();
    }
}
