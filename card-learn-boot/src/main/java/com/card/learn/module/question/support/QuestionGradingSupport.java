package com.card.learn.module.question.support;

import com.card.learn.common.exception.BusinessException;
import com.card.learn.module.content.model.entity.BizCard;
import com.card.learn.module.question.model.dto.QuestionOptionDTO;
import com.card.learn.module.question.model.dto.QuestionSaveDTO;
import org.springframework.util.StringUtils;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 题库纯计算支撑：客观题判分、SHA-256 指纹去重、Markdown 批导解析与词元匹配打分
 */
public final class QuestionGradingSupport {

    private static final Pattern TOKEN_PATTERN = Pattern.compile("[A-Za-z0-9_+\\-#]{2,}|[\\u4e00-\\u9fa5]{2,}");
    private static final Set<String> STOP_WORDS = new HashSet<String>(Arrays.asList(
            "什么", "如何", "怎么", "哪些", "以下", "关于", "下列", "说法", "正确", "错误", "不是",
            "主要", "基本", "概念", "区别", "特点", "原理", "作用", "过程", "方法", "常见", "包括",
            "问题", "题目", "选项", "解析", "答案", "进行", "可以", "一个", "以及", "其中", "如果"
    ));

    private QuestionGradingSupport() {
    }

    public static boolean isObjectiveType(String questionType) {
        if (questionType == null) {
            return false;
        }
        String t = questionType.trim().toUpperCase(Locale.ROOT);
        return "SINGLE".equals(t) || "MULTIPLE".equals(t) || "JUDGE".equals(t) || "FILL_BLANK".equals(t);
    }

    public static boolean gradeAnswer(String questionType, String standardAnswer, String userAnswer) {
        if (!StringUtils.hasText(standardAnswer) || !StringUtils.hasText(userAnswer)) {
            return false;
        }
        String type = questionType == null ? "SINGLE" : questionType.trim().toUpperCase(Locale.ROOT);
        String std = standardAnswer.trim();
        String usr = userAnswer.trim();

        if ("SINGLE".equals(type)) {
            return normalizeSingleLetter(std).equals(normalizeSingleLetter(usr));
        }
        if ("MULTIPLE".equals(type)) {
            return normalizeMultipleLetters(std).equals(normalizeMultipleLetters(usr));
        }
        if ("JUDGE".equals(type)) {
            return normalizeJudge(std).equals(normalizeJudge(usr));
        }
        if ("FILL_BLANK".equals(type)) {
            String normalizedUsr = usr.replaceAll("\\s+", " ").toLowerCase(Locale.ROOT);
            String[] accepted = std.split("\\|\\|");
            for (String candidate : accepted) {
                if (candidate.trim().replaceAll("\\s+", " ").toLowerCase(Locale.ROOT).equals(normalizedUsr)) {
                    return true;
                }
            }
            return false;
        }
        return std.equalsIgnoreCase(usr);
    }

    public static String computeContentHash(Long subjectId, String stem, String optionsJson) {
        String normalizedStem = stem == null ? "" : stem.replaceAll("\\s+", "").toLowerCase(Locale.ROOT);
        String normalizedOpts = optionsJson == null ? "" : optionsJson.replaceAll("\\s+", "").toLowerCase(Locale.ROOT);
        String raw = (subjectId == null ? "0" : subjectId.toString()) + "|" + normalizedStem + "|" + normalizedOpts;
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] digest = md.digest(raw.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder(digest.length * 2);
            for (byte b : digest) {
                sb.append(String.format("%02x", b));
            }
            return sb.toString();
        } catch (Exception e) {
            throw new BusinessException("生成题目指纹失败");
        }
    }

    public static List<QuestionSaveDTO> parseMarkdownQuestions(String raw, Long defaultSubjectId, Long defaultSourceId) {
        if (!StringUtils.hasText(raw)) {
            return Collections.emptyList();
        }
        String[] blocks = raw.split("(?m)^\\s*---\\s*$");
        List<QuestionSaveDTO> list = new ArrayList<QuestionSaveDTO>();
        Pattern optPattern = Pattern.compile("^([A-H])[\\.、:：\\)\\s]+(.+)$");
        for (String block : blocks) {
            String trimmed = block.trim();
            if (trimmed.isEmpty()) {
                continue;
            }
            QuestionSaveDTO q = new QuestionSaveDTO();
            q.setSubjectId(defaultSubjectId);
            q.setSourceId(defaultSourceId);
            q.setQuestionType("SINGLE");
            q.setDifficultyLevel(3);

            List<QuestionOptionDTO> options = new ArrayList<QuestionOptionDTO>();
            StringBuilder stemBuf = new StringBuilder();
            StringBuilder analysisBuf = new StringBuilder();
            boolean inAnalysis = false;

            String[] lines = trimmed.split("\\r?\\n");
            for (String rawLine : lines) {
                String line = rawLine.trim();
                if (line.isEmpty()) {
                    continue;
                }
                if (line.startsWith("题型：") || line.startsWith("题型:")) {
                    q.setQuestionType(parseQuestionTypeLabel(line.substring(3)));
                    continue;
                }
                if (line.startsWith("答案：") || line.startsWith("答案:")) {
                    q.setAnswer(line.substring(3).trim());
                    inAnalysis = false;
                    continue;
                }
                if (line.startsWith("出处：") || line.startsWith("出处:")) {
                    q.setSourceDetail(line.substring(3).trim());
                    continue;
                }
                if (line.startsWith("难度：") || line.startsWith("难度:")) {
                    try {
                        q.setDifficultyLevel(Integer.valueOf(line.substring(3).trim()));
                    } catch (Exception ignored) {
                        q.setDifficultyLevel(3);
                    }
                    continue;
                }
                if (line.startsWith("解析：") || line.startsWith("解析:")) {
                    inAnalysis = true;
                    String rest = line.substring(3).trim();
                    if (!rest.isEmpty()) {
                        analysisBuf.append(rest);
                    }
                    continue;
                }
                if (inAnalysis) {
                    if (analysisBuf.length() > 0) {
                        analysisBuf.append('\n');
                    }
                    analysisBuf.append(line);
                    continue;
                }
                Matcher om = optPattern.matcher(line);
                if (om.matches()) {
                    QuestionOptionDTO opt = new QuestionOptionDTO();
                    opt.setKey(om.group(1));
                    opt.setText(om.group(2).trim());
                    options.add(opt);
                    continue;
                }
                String cleanStemLine = line.replaceFirst("^#{1,4}\\s*", "");
                if (stemBuf.length() > 0) {
                    stemBuf.append('\n');
                }
                stemBuf.append(cleanStemLine);
            }
            q.setStem(stemBuf.toString().trim());
            q.setOptions(options);
            q.setAnalysis(analysisBuf.toString().trim());
            if ("SINGLE".equals(q.getQuestionType()) && q.getAnswer() != null && q.getAnswer().contains(",")) {
                q.setQuestionType("MULTIPLE");
            }
            list.add(q);
        }
        return list;
    }

    public static Set<String> extractTokens(String text) {
        if (!StringUtils.hasText(text)) {
            return Collections.emptySet();
        }
        Set<String> tokens = new LinkedHashSet<String>();
        Matcher m = TOKEN_PATTERN.matcher(text.toLowerCase(Locale.ROOT));
        while (m.find()) {
            String segment = m.group();
            if (segment.matches("[a-z0-9_+\\-#]{2,}")) {
                tokens.add(segment);
            } else {
                if (segment.length() <= 6 && !STOP_WORDS.contains(segment)) {
                    tokens.add(segment);
                }
                for (int len = 2; len <= Math.min(4, segment.length()); len++) {
                    for (int i = 0; i <= segment.length() - len; i++) {
                        String gram = segment.substring(i, i + len);
                        if (!STOP_WORDS.contains(gram)) {
                            tokens.add(gram);
                        }
                    }
                }
            }
        }
        return tokens;
    }

    public static ScoredCardCandidate scoreCardMatch(BizCard card, String questionTextLower, Set<String> questionTokens) {
        String front = card.getFrontContent() == null ? "" : card.getFrontContent().toLowerCase(Locale.ROOT);
        String back = card.getBackContent() == null ? "" : card.getBackContent().toLowerCase(Locale.ROOT);

        Set<String> frontTokens = extractTokens(front);
        Set<String> backTokens = extractTokens(back);

        double score = 0.0;
        LinkedHashSet<String> matched = new LinkedHashSet<String>();

        for (String token : frontTokens) {
            if (token.length() >= 2 && questionTextLower.contains(token)) {
                score += token.length() >= 3 ? 0.24 : 0.14;
                if (matched.size() < 4) {
                    matched.add(token);
                }
            }
        }
        int backHits = 0;
        for (String token : backTokens) {
            if (token.length() >= 2 && questionTokens.contains(token)) {
                backHits++;
                if (matched.size() < 4 && token.length() >= 3) {
                    matched.add(token);
                }
            }
        }
        score += Math.min(0.45, backHits * 0.04);

        if (score <= 0.0) {
            return null;
        }
        ScoredCardCandidate candidate = new ScoredCardCandidate();
        candidate.card = card;
        candidate.score = Math.min(0.98, score);
        candidate.matchedKeywords = new ArrayList<String>(matched);
        return candidate;
    }

    private static String parseQuestionTypeLabel(String raw) {
        String val = raw.trim().toUpperCase(Locale.ROOT);
        if (val.contains("多选") || "MULTIPLE".equals(val)) {
            return "MULTIPLE";
        }
        if (val.contains("判断") || "JUDGE".equals(val)) {
            return "JUDGE";
        }
        if (val.contains("填空") || "FILL_BLANK".equals(val)) {
            return "FILL_BLANK";
        }
        if (val.contains("简答") || val.contains("综合") || "ESSAY".equals(val)) {
            return "ESSAY";
        }
        return "SINGLE";
    }

    private static String normalizeSingleLetter(String input) {
        String cleaned = input.trim().toUpperCase(Locale.ROOT).replaceAll("[^A-Z0-9]", "");
        return cleaned.isEmpty() ? input.trim().toUpperCase(Locale.ROOT) : cleaned;
    }

    private static String normalizeMultipleLetters(String input) {
        String upper = input.trim().toUpperCase(Locale.ROOT);
        TreeSet<String> letters = new TreeSet<String>();
        for (int i = 0; i < upper.length(); i++) {
            char c = upper.charAt(i);
            if (c >= 'A' && c <= 'Z') {
                letters.add(String.valueOf(c));
            }
        }
        return letters.isEmpty() ? upper : String.join(",", letters);
    }

    private static String normalizeJudge(String input) {
        String s = input.trim().toUpperCase(Locale.ROOT);
        if ("正确".equals(s) || "对".equals(s) || "T".equals(s) || "TRUE".equals(s)
                || "Y".equals(s) || "YES".equals(s) || "1".equals(s) || "√".equals(s)) {
            return "TRUE";
        }
        if ("错误".equals(s) || "错".equals(s) || "F".equals(s) || "FALSE".equals(s)
                || "N".equals(s) || "NO".equals(s) || "0".equals(s) || "×".equals(s)) {
            return "FALSE";
        }
        return s;
    }

    public static class ScoredCardCandidate {
        public BizCard card;
        public double score;
        public List<String> matchedKeywords;
    }
}
