package com.card.learn.module.learning.exam;

import com.card.learn.module.content.graph.LexicalFallbackEmbedder;
import com.card.learn.module.content.graph.VectorSimilarityUtil;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 简答题批改结果解析与离线关键词降级评分器（v2.2）
 */
public final class EssayGradeParser {

    private static final Pattern SCORE_PATTERN = Pattern.compile("\"score\"\\s*:\\s*([0-9]+(?:\\.[0-9]+)?)");
    private static final Pattern FEEDBACK_PATTERN = Pattern.compile("\"feedback\"\\s*:\\s*\"([^\"]{1,500})\"");

    private EssayGradeParser() {
    }

    public static final class GradeResult {
        private final BigDecimal scoreAwarded;
        private final int isCorrect;
        private final String feedback;
        private final String gradeMode;

        public GradeResult(BigDecimal scoreAwarded, int isCorrect, String feedback) {
            this(scoreAwarded, isCorrect, feedback, "LEXICAL_FALLBACK");
        }

        public GradeResult(BigDecimal scoreAwarded, int isCorrect, String feedback, String gradeMode) {
            this.scoreAwarded = scoreAwarded;
            this.isCorrect = isCorrect;
            this.feedback = feedback;
            this.gradeMode = gradeMode;
        }

        public BigDecimal getScoreAwarded() {
            return scoreAwarded;
        }

        public int getIsCorrect() {
            return isCorrect;
        }

        public String getFeedback() {
            return feedback;
        }

        public String getGradeMode() {
            return gradeMode;
        }
    }

    /** 解析 LLM 返回的 JSON 评分；若格式异常则回退至关键词覆盖率评分 */
    public static GradeResult parseOrFallback(
            String rawLlmText, String userAnswer, String referenceAnswer, BigDecimal fullScore) {
        BigDecimal maxScore = fullScore == null ? BigDecimal.ZERO : fullScore;
        if (rawLlmText != null) {
            Matcher sm = SCORE_PATTERN.matcher(rawLlmText);
            if (sm.find()) {
                BigDecimal parsed = clampScore(new BigDecimal(sm.group(1)), maxScore);
                Matcher fm = FEEDBACK_PATTERN.matcher(rawLlmText);
                String feedback = fm.find() ? fm.group(1) : "已完成智能评分";
                int correct = isPassing(parsed, maxScore) ? 1 : 0;
                return new GradeResult(parsed, correct, feedback, "LLM");
            }
        }
        return gradeByKeywordOverlap(userAnswer, referenceAnswer, maxScore);
    }

    /** 离线降级：基于用户作答与参考答案的词法相似度计算得分 */
    public static GradeResult gradeByKeywordOverlap(
            String userAnswer, String referenceAnswer, BigDecimal fullScore) {
        BigDecimal maxScore = fullScore == null ? BigDecimal.ZERO : fullScore;
        if (userAnswer == null || userAnswer.trim().isEmpty()) {
            return new GradeResult(BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP), 0, "未作答");
        }
        Map<String, Double> refTerms = LexicalFallbackEmbedder.extractTerms(referenceAnswer);
        Map<String, Double> ansTerms = LexicalFallbackEmbedder.extractTerms(userAnswer);
        double sim = VectorSimilarityUtil.sparseCosine(refTerms, ansTerms);
        double ratio = Math.min(1.0, sim * 1.35);
        BigDecimal score = clampScore(maxScore.multiply(BigDecimal.valueOf(ratio)), maxScore);
        int pct = (int) Math.round(ratio * 100.0);
        String fb = "参考答案要点匹配度约 " + pct + "%（离线关键词评分）";
        return new GradeResult(score, isPassing(score, maxScore) ? 1 : 0, fb);
    }

    private static BigDecimal clampScore(BigDecimal score, BigDecimal maxScore) {
        BigDecimal clamped = score.max(BigDecimal.ZERO).min(maxScore);
        return clamped.setScale(2, RoundingMode.HALF_UP);
    }

    private static boolean isPassing(BigDecimal score, BigDecimal maxScore) {
        if (maxScore.compareTo(BigDecimal.ZERO) <= 0) {
            return false;
        }
        return score.compareTo(maxScore.multiply(new BigDecimal("0.60"))) >= 0;
    }
}
