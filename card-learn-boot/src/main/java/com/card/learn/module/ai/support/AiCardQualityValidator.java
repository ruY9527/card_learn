package com.card.learn.module.ai.support;

import com.card.learn.module.ai.model.dto.AiCardDTO;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * AI 生成卡片规则质检器（纯规则、无外部依赖，便于单元测试）。
 * 检查项：非空、正反面长度、LaTeX $ 成对闭合、泛化缺主语、标签数量、同批规范化标题去重。
 * 为每张卡片附加 qualityScore（0-100）与 warnings。
 */
@Component
public class AiCardQualityValidator {

    private static final int FRONT_MIN_LENGTH = 4;
    private static final int FRONT_MAX_LENGTH = 300;
    private static final int BACK_MIN_LENGTH = 50;
    private static final int BACK_MAX_LENGTH = 300;
    private static final int TAGS_MAX = 3;
    private static final int DEFAULT_DIFFICULTY = 3;
    private static final int DIFFICULTY_MIN = 1;
    private static final int DIFFICULTY_MAX = 5;

    /** 泛化缺主语：以代词开头且询问定义/概念/作用/区别等 */
    private static final Pattern GENERIC_FRONT_PATTERN = Pattern.compile(
            "^(它|它们|其|这个|那个|该|这|那|此)(的)?.*(定义|含义|概念|作用|特点|原理|区别|是什么|指的是)");

    /** 标题规范化时去除的空白与标点 */
    private static final Pattern TITLE_NOISE_PATTERN = Pattern.compile("[\\s？?。.,，、：:；;！!\"'“”‘’（）()【】\\[\\]《》<>-]");

    /**
     * 批量处理：过滤空卡片、同批规范化标题去重、截断至 maxCards，并逐张质检。
     */
    public List<AiCardDTO> processBatch(List<AiCardDTO> rawCards, int maxCards) {
        List<AiCardDTO> result = new ArrayList<>();
        if (rawCards == null || rawCards.isEmpty()) {
            return result;
        }
        int limit = maxCards <= 0 ? Integer.MAX_VALUE : maxCards;
        Set<String> seenTitles = new HashSet<>();
        for (AiCardDTO raw : rawCards) {
            if (result.size() >= limit) {
                break;
            }
            if (raw == null) {
                continue;
            }
            String front = safeTrim(raw.getFrontContent());
            String back = safeTrim(raw.getBackContent());
            if (front.isEmpty() || back.isEmpty()) {
                continue;
            }
            String titleKey = normalizeTitle(front);
            if (titleKey.isEmpty() || !seenTitles.add(titleKey)) {
                continue;
            }
            AiCardDTO card = new AiCardDTO();
            card.setFrontContent(front);
            card.setBackContent(back);
            card.setDifficultyLevel(normalizeDifficulty(raw.getDifficultyLevel()));
            card.setTags(normalizeTags(raw.getTags()));
            evaluate(card);
            result.add(card);
        }
        return result;
    }

    /**
     * 对单张卡片执行质检并回填 qualityScore 与 warnings
     */
    public void evaluate(AiCardDTO card) {
        int score = 100;
        List<String> warnings = new ArrayList<>();
        String front = safeTrim(card.getFrontContent());
        String back = safeTrim(card.getBackContent());

        if (front.length() < FRONT_MIN_LENGTH) {
            score -= 20;
            warnings.add("正面题干过短，建议补充完整提问");
        }
        if (front.length() > FRONT_MAX_LENGTH) {
            score -= 5;
            warnings.add("正面题干过长，建议控制在 300 字以内");
        }
        if (isGenericFront(front)) {
            score -= 25;
            warnings.add("题干缺少明确主语，请避免使用“它/其/这个”等指代");
        }
        if (back.length() < BACK_MIN_LENGTH) {
            score -= 10;
            warnings.add("解析偏短，建议 50-300 字并给出结构化要点");
        }
        if (back.length() > BACK_MAX_LENGTH) {
            score -= 10;
            warnings.add("解析偏长（超过 300 字），建议精简为要点");
        }
        if (!hasBalancedDollar(front) || !hasBalancedDollar(back)) {
            score -= 15;
            warnings.add("LaTeX 公式 $ 符号未成对闭合");
        }
        List<String> tags = card.getTags();
        if (tags == null || tags.isEmpty()) {
            score -= 5;
            warnings.add("缺少标签，建议添加 1-3 个标签");
        } else if (tags.size() > TAGS_MAX) {
            score -= 5;
            warnings.add("标签数量超过 3 个，建议精简");
        }

        if (score < 0) {
            score = 0;
        }
        if (score > 100) {
            score = 100;
        }
        card.setQualityScore(score);
        card.setWarnings(warnings);
    }

    /**
     * 判断题干是否泛化缺主语（如“它的定义是什么”）
     */
    public boolean isGenericFront(String front) {
        if (front == null) {
            return false;
        }
        return GENERIC_FRONT_PATTERN.matcher(front.trim()).find();
    }

    /**
     * 校验文本中未转义的 $ 是否成对出现（$$ 计为两个 $）
     */
    public boolean hasBalancedDollar(String text) {
        if (text == null || text.isEmpty()) {
            return true;
        }
        int count = 0;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c != '$') {
                continue;
            }
            if (i > 0 && text.charAt(i - 1) == '\\') {
                continue;
            }
            count++;
        }
        return count % 2 == 0;
    }

    /**
     * 规范化标题用于同批去重：转小写并去除空白与常见标点
     */
    public String normalizeTitle(String front) {
        if (front == null) {
            return "";
        }
        String lowered = front.trim().toLowerCase();
        return TITLE_NOISE_PATTERN.matcher(lowered).replaceAll("");
    }

    private int normalizeDifficulty(Integer difficultyLevel) {
        if (difficultyLevel == null) {
            return DEFAULT_DIFFICULTY;
        }
        if (difficultyLevel < DIFFICULTY_MIN || difficultyLevel > DIFFICULTY_MAX) {
            return DEFAULT_DIFFICULTY;
        }
        return difficultyLevel;
    }

    private List<String> normalizeTags(List<String> rawTags) {
        List<String> tags = new ArrayList<>();
        if (rawTags == null) {
            return tags;
        }
        Set<String> unique = new LinkedHashSet<>();
        for (String tag : rawTags) {
            String trimmed = safeTrim(tag);
            if (!trimmed.isEmpty()) {
                unique.add(trimmed);
            }
            if (unique.size() >= TAGS_MAX) {
                break;
            }
        }
        tags.addAll(unique);
        return tags;
    }

    private String safeTrim(String value) {
        return value == null ? "" : value.trim();
    }
}
