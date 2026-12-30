package com.card.learn.module.content.transfer;

import com.card.learn.common.constant.CardType;
import com.card.learn.common.constant.TransferFormat;
import com.card.learn.common.exception.BusinessException;
import com.card.learn.module.content.model.dto.CardResourceDTO;
import com.card.learn.module.content.model.vo.ImportCardItem;
import com.card.learn.module.content.util.ClozeSyntaxUtil;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 多格式卡片文件解析器（v1.7）
 * <p>支持：
 * 1. JSON：数组或 { "cards": [...] }，兼容 sql/json/all/*.json 与 book_pipeline 格式；
 * 2. MARKDOWN：标题式（## 问题 + 正文 + --- 分隔）或问答式（Q: / A:），支持元数据注释；
 * 3. ANKI_TSV：制表符分隔（正面\t反面[\t标签]），自动跳过 # 头部指令行并识别 Cloze。</p>
 */
@Component
@RequiredArgsConstructor
public class CardFileParser {

    private static final Pattern META_COMMENT_PATTERN = Pattern.compile("<!--\\s*(.*?)\\s*-->");

    private final ObjectMapper objectMapper;

    @Data
    public static class ParseResult {
        private TransferFormat detectedFormat;
        private List<ImportCardItem> items = new ArrayList<ImportCardItem>();
        private List<String> errors = new ArrayList<String>();
    }

    public ParseResult parse(byte[] bytes, String fileName, TransferFormat requestedFormat) {
        if (bytes == null || bytes.length == 0) {
            throw new BusinessException("上传文件内容为空");
        }
        String text = stripBom(new String(bytes, StandardCharsets.UTF_8));
        TransferFormat format = detectFormat(text, fileName, requestedFormat);

        ParseResult result = new ParseResult();
        result.setDetectedFormat(format);
        if (format == TransferFormat.JSON) {
            parseJson(text, result);
        } else if (format == TransferFormat.MARKDOWN) {
            parseMarkdown(text, result);
        } else if (format == TransferFormat.ANKI_TSV) {
            parseAnkiTsv(text, result);
        } else {
            throw new BusinessException("不支持的导入格式: " + format);
        }

        // 统一编号与 Cloze 自动识别校验
        for (int i = 0; i < result.getItems().size(); i++) {
            ImportCardItem item = result.getItems().get(i);
            item.setIndex(i);
            if (item.getDifficultyLevel() == null) {
                item.setDifficultyLevel(3);
            }
            if (item.getCardType() == null || item.getCardType().trim().isEmpty()) {
                item.setCardType(ClozeSyntaxUtil.countBlanks(item.getFrontContent()) > 0
                        ? CardType.CLOZE.getCode()
                        : CardType.QA.getCode());
            } else {
                item.setCardType(item.getCardType().trim().toUpperCase());
            }
            if (CardType.CLOZE.getCode().equals(item.getCardType())) {
                try {
                    ClozeSyntaxUtil.validateClozeContent(item.getFrontContent(), item.getCardType());
                } catch (Exception e) {
                    result.getErrors().add("第 " + (i + 1) + " 张挖空卡校验失败: " + e.getMessage());
                }
            }
        }
        return result;
    }

    public TransferFormat detectFormat(String text, String fileName, TransferFormat requestedFormat) {
        if (requestedFormat != null && requestedFormat != TransferFormat.AUTO) {
            return requestedFormat;
        }
        String lowerName = fileName == null ? "" : fileName.trim().toLowerCase();
        if (lowerName.endsWith(".json")) {
            return TransferFormat.JSON;
        }
        if (lowerName.endsWith(".md") || lowerName.endsWith(".markdown")) {
            return TransferFormat.MARKDOWN;
        }
        if (lowerName.endsWith(".tsv") || lowerName.endsWith(".csv")) {
            return TransferFormat.ANKI_TSV;
        }
        String trimmed = text.trim();
        if (trimmed.startsWith("[") || trimmed.startsWith("{")) {
            return TransferFormat.JSON;
        }
        if (trimmed.startsWith("#separator:") || trimmed.contains("\t")) {
            return TransferFormat.ANKI_TSV;
        }
        return TransferFormat.MARKDOWN;
    }

    private void parseJson(String text, ParseResult result) {
        try {
            JsonNode root = objectMapper.readTree(text);
            JsonNode arr = root.isArray() ? root : root.path("cards");
            if (!arr.isArray()) {
                result.getErrors().add("JSON 根节点必须是数组或包含 cards 数组字段");
                return;
            }
            int idx = 0;
            for (JsonNode node : arr) {
                idx++;
                String front = readText(node, "frontContent", "front_content", "front", "question");
                String back = readText(node, "backContent", "back_content", "back", "answer");
                if (front.isEmpty() || back.isEmpty()) {
                    result.getErrors().add("JSON 第 " + idx + " 条缺少正面或反面内容");
                    continue;
                }
                ImportCardItem item = new ImportCardItem();
                item.setFrontContent(front);
                item.setBackContent(back);
                item.setDifficultyLevel(node.path("difficultyLevel").asInt(
                        node.path("difficulty_level").asInt(node.path("difficulty").asInt(3))));
                item.setCardType(readText(node, "cardType", "card_type", "type"));
                item.setChapterPath(readText(node, "chapterPath", "chapter_path", "chapter", "chapterName"));
                item.setTags(readStringList(node.path("tags")));
                item.setResources(readResourceList(node.path("resources")));
                result.getItems().add(item);
            }
        } catch (IOException e) {
            result.getErrors().add("JSON 解析失败: " + e.getMessage());
        }
    }

    private List<CardResourceDTO> readResourceList(JsonNode resNode) {
        if (resNode == null || !resNode.isArray()) {
            return null;
        }
        List<CardResourceDTO> list = new ArrayList<CardResourceDTO>();
        for (JsonNode n : resNode) {
            String url = readText(n, "url");
            if (url.isEmpty()) {
                continue;
            }
            CardResourceDTO dto = new CardResourceDTO();
            dto.setUrl(url);
            dto.setTitle(readText(n, "title"));
            dto.setResourceType(readText(n, "resourceType", "resource_type", "type"));
            dto.setPlatform(readText(n, "platform"));
            dto.setExtractedSummary(readText(n, "extractedSummary", "extracted_summary", "summary"));
            if (n.has("startSeconds") && !n.path("startSeconds").isNull()) {
                dto.setStartSeconds(n.path("startSeconds").asInt(0));
            } else if (n.has("start_seconds") && !n.path("start_seconds").isNull()) {
                dto.setStartSeconds(n.path("start_seconds").asInt(0));
            }
            list.add(dto);
        }
        return list.isEmpty() ? null : list;
    }

    private void parseMarkdown(String text, ParseResult result) {
        String normalized = text.replace("\r\n", "\n").replace("\r", "\n");
        if (normalized.contains("\nQ:") || normalized.startsWith("Q:")
                || normalized.contains("\nQ：") || normalized.startsWith("Q：")) {
            parseQaMarkdown(normalized, result);
            return;
        }
        // 标题式：按 ## 切分卡片，单级 # 作为当前章节上下文
        String[] lines = normalized.split("\n");
        String currentTopChapter = null;
        String currentFront = null;
        StringBuilder currentBack = new StringBuilder();
        ImportCardItem pendingMeta = new ImportCardItem();

        for (String line : lines) {
            String trimmed = line.trim();
            if (trimmed.startsWith("# ") && !trimmed.startsWith("## ")) {
                flushMarkdownCard(currentFront, currentBack, currentTopChapter, pendingMeta, result);
                currentFront = null;
                currentBack.setLength(0);
                pendingMeta = new ImportCardItem();
                currentTopChapter = trimmed.substring(2).trim();
            } else if (trimmed.startsWith("## ")) {
                flushMarkdownCard(currentFront, currentBack, currentTopChapter, pendingMeta, result);
                currentFront = trimmed.substring(3).trim();
                currentBack.setLength(0);
                pendingMeta = new ImportCardItem();
            } else if ("---".equals(trimmed) || "***".equals(trimmed)) {
                flushMarkdownCard(currentFront, currentBack, currentTopChapter, pendingMeta, result);
                currentFront = null;
                currentBack.setLength(0);
                pendingMeta = new ImportCardItem();
            } else if (currentFront != null) {
                Matcher metaMatcher = META_COMMENT_PATTERN.matcher(trimmed);
                if (metaMatcher.matches()) {
                    applyMetaPairs(metaMatcher.group(1), pendingMeta);
                } else {
                    currentBack.append(line).append('\n');
                }
            }
        }
        flushMarkdownCard(currentFront, currentBack, currentTopChapter, pendingMeta, result);
    }

    private void parseQaMarkdown(String normalized, ParseResult result) {
        String[] blocks = normalized.split("(?m)^\\s*---\\s*$");
        int blockNo = 0;
        for (String block : blocks) {
            blockNo++;
            String trimmedBlock = block.trim();
            if (trimmedBlock.isEmpty()) {
                continue;
            }
            String[] lines = trimmedBlock.split("\n");
            StringBuilder front = new StringBuilder();
            StringBuilder back = new StringBuilder();
            ImportCardItem item = new ImportCardItem();
            int state = 0; // 1=Q, 2=A

            for (String line : lines) {
                String t = line.trim();
                if (t.startsWith("Q:") || t.startsWith("Q：")) {
                    state = 1;
                    front.append(t.substring(2).trim()).append('\n');
                } else if (t.startsWith("A:") || t.startsWith("A：")) {
                    state = 2;
                    back.append(t.substring(2).trim()).append('\n');
                } else if (t.startsWith("Tags:") || t.startsWith("tags:")) {
                    item.setTags(splitTags(t.substring(5)));
                } else if (t.startsWith("Chapter:") || t.startsWith("chapter:")) {
                    item.setChapterPath(t.substring(8).trim());
                } else if (t.startsWith("Type:") || t.startsWith("type:")) {
                    item.setCardType(t.substring(5).trim());
                } else if (t.startsWith("Difficulty:") || t.startsWith("difficulty:")) {
                    item.setDifficultyLevel(parseIntOrDefault(t.substring(11).trim(), 3));
                } else if (state == 1) {
                    front.append(line).append('\n');
                } else if (state == 2) {
                    back.append(line).append('\n');
                }
            }
            String f = front.toString().trim();
            String b = back.toString().trim();
            if (f.isEmpty() || b.isEmpty()) {
                result.getErrors().add("Markdown 第 " + blockNo + " 块缺少 Q: 或 A: 内容");
                continue;
            }
            item.setFrontContent(f);
            item.setBackContent(b);
            result.getItems().add(item);
        }
    }

    private void parseAnkiTsv(String text, ParseResult result) {
        String normalized = text.replace("\r\n", "\n").replace("\r", "\n");
        String[] lines = normalized.split("\n");
        for (int i = 0; i < lines.length; i++) {
            String rawLine = lines[i];
            String trimmed = rawLine.trim();
            if (trimmed.isEmpty() || trimmed.startsWith("#")) {
                continue;
            }
            String[] cols = rawLine.split("\t", -1);
            if (cols.length < 2) {
                result.getErrors().add("第 " + (i + 1) + " 行未包含制表符分隔的正反面列");
                continue;
            }
            String front = unescapeAnkiField(cols[0]);
            String back = unescapeAnkiField(cols[1]);
            if (front.isEmpty() || back.isEmpty()) {
                result.getErrors().add("第 " + (i + 1) + " 行正面或反面为空");
                continue;
            }
            ImportCardItem item = new ImportCardItem();
            item.setFrontContent(front);
            item.setBackContent(back);
            if (cols.length >= 3 && !cols[2].trim().isEmpty()) {
                item.setTags(splitTags(cols[2].trim().replace(' ', ',')));
            }
            if (cols.length >= 4 && !cols[3].trim().isEmpty()) {
                item.setChapterPath(unescapeAnkiField(cols[3]));
            }
            result.getItems().add(item);
        }
    }

    private void flushMarkdownCard(String front, StringBuilder back, String defaultChapter,
                                   ImportCardItem meta, ParseResult result) {
        if (front == null || front.trim().isEmpty()) {
            return;
        }
        String backStr = back.toString().trim();
        if (backStr.isEmpty()) {
            result.getErrors().add("Markdown 标题「" + front + "」下方缺少反面内容");
            return;
        }
        ImportCardItem item = new ImportCardItem();
        item.setFrontContent(front.trim());
        item.setBackContent(backStr);
        item.setTags(meta.getTags());
        item.setCardType(meta.getCardType());
        item.setDifficultyLevel(meta.getDifficultyLevel() != null ? meta.getDifficultyLevel() : 3);
        item.setChapterPath(meta.getChapterPath() != null && !meta.getChapterPath().isEmpty()
                ? meta.getChapterPath() : defaultChapter);
        result.getItems().add(item);
    }

    private void applyMetaPairs(String metaText, ImportCardItem target) {
        String[] pairs = metaText.split("\\|");
        for (String pair : pairs) {
            int colon = pair.indexOf(':');
            if (colon <= 0) {
                continue;
            }
            String key = pair.substring(0, colon).trim().toLowerCase();
            String val = pair.substring(colon + 1).trim();
            if ("tags".equals(key)) {
                target.setTags(splitTags(val));
            } else if ("chapter".equals(key)) {
                target.setChapterPath(val);
            } else if ("type".equals(key)) {
                target.setCardType(val);
            } else if ("difficulty".equals(key)) {
                target.setDifficultyLevel(parseIntOrDefault(val, 3));
            }
        }
    }

    private String unescapeAnkiField(String raw) {
        String s = raw == null ? "" : raw.trim();
        if (s.length() >= 2 && s.startsWith("\"") && s.endsWith("\"")) {
            s = s.substring(1, s.length() - 1).replace("\"\"", "\"");
        }
        return s.replace("<br>", "\n").replace("<br/>", "\n").replace("<br />", "\n").trim();
    }

    private List<String> splitTags(String raw) {
        List<String> tags = new ArrayList<String>();
        if (raw == null || raw.trim().isEmpty()) {
            return tags;
        }
        for (String part : raw.split("[,，;；]")) {
            String t = part.trim();
            if (!t.isEmpty() && !tags.contains(t)) {
                tags.add(t);
            }
        }
        return tags;
    }

    private String stripBom(String text) {
        if (text != null && !text.isEmpty() && text.charAt(0) == '\uFEFF') {
            return text.substring(1);
        }
        return text;
    }

    private String readText(JsonNode node, String... keys) {
        for (String key : keys) {
            JsonNode v = node.get(key);
            if (v != null && !v.isNull() && !v.asText().trim().isEmpty()) {
                return v.asText().trim();
            }
        }
        return "";
    }

    private List<String> readStringList(JsonNode node) {
        List<String> list = new ArrayList<String>();
        if (node != null && node.isArray()) {
            for (JsonNode elem : node) {
                String val = elem.asText("").trim();
                if (!val.isEmpty()) {
                    list.add(val);
                }
            }
        } else if (node != null && node.isTextual()) {
            return splitTags(node.asText());
        }
        return list;
    }

    private int parseIntOrDefault(String raw, int fallback) {
        try {
            return Integer.parseInt(raw.trim());
        } catch (NumberFormatException e) {
            return fallback;
        }
    }
}
