package com.card.learn.module.content.transfer;

import com.card.learn.common.constant.TransferFormat;
import com.card.learn.common.exception.BusinessException;
import com.card.learn.module.content.model.dto.CardResourceDTO;
import com.card.learn.module.content.model.vo.ImportCardItem;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/**
 * 多格式卡片导出器（v1.7，纯 JDK 标准库，无原生依赖）
 * <p>支持：JSON / MARKDOWN（按章节分组）/ ANKI_TSV（Anki 2.1.54+ 标准头）/ ZIP 全格式打包</p>
 */
@Component
@RequiredArgsConstructor
public class CardFileExporter {

    private final ObjectMapper objectMapper;

    @Data
    @AllArgsConstructor
    public static class ExportPayload {
        private String fileName;
        private String contentType;
        private byte[] bytes;
    }

    public ExportPayload export(String title, List<ImportCardItem> cards, TransferFormat format) {
        String safeTitle = sanitizeFileName(title == null || title.trim().isEmpty() ? "cards_export" : title);
        TransferFormat target = (format == null || format == TransferFormat.AUTO) ? TransferFormat.JSON : format;

        if (target == TransferFormat.JSON) {
            return new ExportPayload(safeTitle + ".json", "application/json;charset=UTF-8", toJsonBytes(cards));
        }
        if (target == TransferFormat.MARKDOWN) {
            return new ExportPayload(safeTitle + ".md", "text/markdown;charset=UTF-8", toMarkdownBytes(title, cards));
        }
        if (target == TransferFormat.ANKI_TSV) {
            return new ExportPayload(safeTitle + "_anki.txt", "text/plain;charset=UTF-8", toAnkiTsvBytes(cards));
        }
        if (target == TransferFormat.ZIP) {
            return new ExportPayload(safeTitle + "_bundle.zip", "application/zip", toZipBytes(title, cards));
        }
        throw new BusinessException("不支持的导出格式: " + target);
    }

    public byte[] toJsonBytes(List<ImportCardItem> cards) {
        try {
            ObjectMapper pretty = objectMapper.copy().enable(SerializationFeature.INDENT_OUTPUT);
            List<Map<String, Object>> out = new ArrayList<Map<String, Object>>();
            for (ImportCardItem item : cards) {
                Map<String, Object> m = new LinkedHashMap<String, Object>();
                m.put("frontContent", item.getFrontContent());
                m.put("backContent", item.getBackContent());
                m.put("cardType", item.getCardType() == null ? "QA" : item.getCardType());
                m.put("difficultyLevel", item.getDifficultyLevel() == null ? 3 : item.getDifficultyLevel());
                m.put("chapterPath", item.getChapterPath());
                m.put("tags", item.getTags() == null ? new ArrayList<String>() : item.getTags());
                if (item.getResources() != null && !item.getResources().isEmpty()) {
                    m.put("resources", item.getResources());
                }
                out.add(m);
            }
            return pretty.writeValueAsBytes(out);
        } catch (IOException e) {
            throw new BusinessException("JSON 导出失败: " + e.getMessage());
        }
    }

    public byte[] toMarkdownBytes(String title, List<ImportCardItem> cards) {
        Map<String, List<ImportCardItem>> grouped = new LinkedHashMap<String, List<ImportCardItem>>();
        for (ImportCardItem item : cards) {
            String chapter = (item.getChapterPath() == null || item.getChapterPath().trim().isEmpty())
                    ? "未归类知识点" : item.getChapterPath().trim();
            List<ImportCardItem> bucket = grouped.get(chapter);
            if (bucket == null) {
                bucket = new ArrayList<ImportCardItem>();
                grouped.put(chapter, bucket);
            }
            bucket.add(item);
        }

        StringBuilder sb = new StringBuilder();
        sb.append("# ").append(title == null || title.trim().isEmpty() ? "知识点复习手册" : title.trim()).append("\n\n");
        sb.append("> 共导出 ").append(cards.size()).append(" 张卡片\n\n");

        for (Map.Entry<String, List<ImportCardItem>> entry : grouped.entrySet()) {
            sb.append("# ").append(entry.getKey()).append("\n\n");
            for (ImportCardItem card : entry.getValue()) {
                sb.append("## ").append(card.getFrontContent()).append("\n");
                sb.append("<!-- type: ").append(card.getCardType() == null ? "QA" : card.getCardType())
                        .append(" | difficulty: ").append(card.getDifficultyLevel() == null ? 3 : card.getDifficultyLevel());
                if (card.getTags() != null && !card.getTags().isEmpty()) {
                    sb.append(" | tags: ").append(joinList(card.getTags(), ", "));
                }
                sb.append(" -->\n\n");
                sb.append(card.getBackContent()).append("\n\n");
                if (card.getResources() != null && !card.getResources().isEmpty()) {
                    sb.append("**延伸资料**\n");
                    for (CardResourceDTO res : card.getResources()) {
                        sb.append("- [").append(res.getTitle() == null ? res.getUrl() : res.getTitle())
                                .append("](").append(res.getUrl()).append(")\n");
                    }
                    sb.append("\n");
                }
                sb.append("---\n\n");
            }
        }
        return sb.toString().getBytes(StandardCharsets.UTF_8);
    }

    public byte[] toAnkiTsvBytes(List<ImportCardItem> cards) {
        StringBuilder sb = new StringBuilder();
        sb.append("#separator:tab\n");
        sb.append("#html:false\n");
        sb.append("#tags column:3\n");
        for (ImportCardItem card : cards) {
            String front = escapeAnkiField(card.getFrontContent());
            String back = escapeAnkiField(card.getBackContent());
            String tags = formatAnkiTags(card.getTags());
            sb.append(front).append('\t').append(back).append('\t').append(tags).append('\n');
        }
        return sb.toString().getBytes(StandardCharsets.UTF_8);
    }

    public byte[] toZipBytes(String title, List<ImportCardItem> cards) {
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        try {
            ZipOutputStream zos = new ZipOutputStream(baos, StandardCharsets.UTF_8);
            try {
                writeZipEntry(zos, "cards.json", toJsonBytes(cards));
                writeZipEntry(zos, "handbook.md", toMarkdownBytes(title, cards));
                writeZipEntry(zos, "anki_import.txt", toAnkiTsvBytes(cards));
            } finally {
                zos.close();
            }
            return baos.toByteArray();
        } catch (IOException e) {
            throw new BusinessException("ZIP 打包导出失败: " + e.getMessage());
        }
    }

    private void writeZipEntry(ZipOutputStream zos, String name, byte[] content) throws IOException {
        zos.putNextEntry(new ZipEntry(name));
        zos.write(content);
        zos.closeEntry();
    }

    private String escapeAnkiField(String raw) {
        if (raw == null) {
            return "";
        }
        String singleLine = raw.replace("\r\n", "\n").replace("\r", "\n")
                .replace("\t", "    ")
                .replace("\n", "<br>");
        if (singleLine.contains("\"")) {
            return "\"" + singleLine.replace("\"", "\"\"") + "\"";
        }
        return singleLine;
    }

    private String formatAnkiTags(List<String> tags) {
        if (tags == null || tags.isEmpty()) {
            return "";
        }
        StringBuilder sb = new StringBuilder();
        for (String tag : tags) {
            if (tag == null || tag.trim().isEmpty()) {
                continue;
            }
            if (sb.length() > 0) {
                sb.append(' ');
            }
            sb.append(tag.trim().replaceAll("\\s+", "_"));
        }
        return sb.toString();
    }

    private String joinList(List<String> list, String sep) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < list.size(); i++) {
            if (i > 0) {
                sb.append(sep);
            }
            sb.append(list.get(i));
        }
        return sb.toString();
    }

    private String sanitizeFileName(String raw) {
        String cleaned = raw.trim().replaceAll("[\\\\/:*?\"<>|\\s]+", "_");
        return cleaned.isEmpty() ? "cards_export" : cleaned;
    }
}
