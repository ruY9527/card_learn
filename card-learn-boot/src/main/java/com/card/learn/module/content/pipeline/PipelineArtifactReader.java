package com.card.learn.module.content.pipeline;

import com.card.learn.common.exception.BusinessException;
import com.card.learn.module.content.model.vo.ImportCardItem;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * 流水线工作目录产物读取器（读取 04_passed/review/rejected.json）
 */
@Component
@RequiredArgsConstructor
public class PipelineArtifactReader {

    private final PipelineRuntimeConfig runtimeConfig;
    private final ObjectMapper objectMapper;

    public List<ImportCardItem> readGradeCards(String bookSlug, String grade) {
        String normalizedGrade = normalizeGrade(grade);
        String fileName = "04_" + normalizedGrade + ".json";
        PipelineRuntimeConfig.Snapshot cfg = runtimeConfig.load();
        File file = BookPipelineRunner.resolveSafeChild(cfg.getWorkDirFile(), bookSlug, fileName);
        if (!file.exists() || !file.isFile()) {
            return Collections.emptyList();
        }
        try {
            String raw = new String(Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8);
            JsonNode root = objectMapper.readTree(raw);
            JsonNode arr = root.isArray() ? root : root.path("cards");
            if (!arr.isArray()) {
                return Collections.emptyList();
            }
            List<ImportCardItem> items = new ArrayList<ImportCardItem>();
            int idx = 0;
            for (JsonNode node : arr) {
                ImportCardItem item = new ImportCardItem();
                item.setIndex(idx++);
                item.setFrontContent(readText(node, "front_content", "frontContent", "front"));
                item.setBackContent(readText(node, "back_content", "backContent", "back"));
                item.setDifficultyLevel(node.path("difficulty_level").asInt(node.path("difficultyLevel").asInt(3)));
                item.setCardType(readText(node, "card_type", "cardType"));
                item.setChapterPath(readText(node, "chapter_path", "chapterPath", "chapter"));
                if (node.has("qa_score") || node.has("qaScore")) {
                    item.setQaScore(node.path("qa_score").asInt(node.path("qaScore").asInt(0)));
                }
                item.setTags(readStringList(node.path("tags")));
                item.setQaReasons(readStringList(
                        node.has("qa_reasons") ? node.path("qa_reasons") : node.path("qaReasons")));
                items.add(item);
            }
            return items;
        } catch (IOException e) {
            throw new BusinessException("读取候选卡片文件失败: " + e.getMessage());
        }
    }

    private String normalizeGrade(String grade) {
        if (grade == null || grade.trim().isEmpty()) {
            return "passed";
        }
        String g = grade.trim().toLowerCase();
        if (!"passed".equals(g) && !"review".equals(g) && !"rejected".equals(g)) {
            throw new BusinessException("不支持的分档类型: " + grade);
        }
        return g;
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
        }
        return list;
    }
}
