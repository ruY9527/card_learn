package com.card.learn.module.learning.exam;

import com.card.learn.common.constant.QuestionType;
import com.card.learn.module.learning.model.entity.BizExamAnswer;
import com.card.learn.module.learning.model.entity.BizExamQuestion;
import com.card.learn.module.learning.model.vo.ExamReportVO;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 真题/模拟卷自动判分与诊断报告纯计算引擎（v2.0）
 */
public final class ExamPaperScorer {

    private ExamPaperScorer() {
    }

    /** 单题判分结果 */
    public static final class ScoreOutcome {
        private final Integer isCorrect;
        private final BigDecimal scoreAwarded;

        public ScoreOutcome(Integer isCorrect, BigDecimal scoreAwarded) {
            this.isCorrect = isCorrect;
            this.scoreAwarded = scoreAwarded;
        }

        public Integer getIsCorrect() {
            return isCorrect;
        }

        public BigDecimal getScoreAwarded() {
            return scoreAwarded;
        }
    }

    /** 规范化选择题答案（去空格、大写、多选去重排序，如 " c, a " -> "AC"） */
    public static String normalizeChoiceAnswer(String raw) {
        if (raw == null) {
            return "";
        }
        String cleaned = raw.toUpperCase().replaceAll("[^A-Z]", "");
        char[] chars = cleaned.toCharArray();
        Arrays.sort(chars);
        StringBuilder sb = new StringBuilder();
        for (char c : chars) {
            if (sb.length() == 0 || sb.charAt(sb.length() - 1) != c) {
                sb.append(c);
            }
        }
        return sb.toString();
    }

    public static ScoreOutcome scoreQuestion(BizExamQuestion question, String userAnswer) {
        BigDecimal fullScore = question.getScore() == null ? BigDecimal.ZERO : question.getScore();
        QuestionType type = QuestionType.fromCode(question.getQuestionType());
        if (type == QuestionType.ESSAY) {
            return new ScoreOutcome(null, BigDecimal.ZERO);
        }
        String expected = normalizeChoiceAnswer(question.getAnswer());
        String actual = normalizeChoiceAnswer(userAnswer);
        if (!expected.isEmpty() && expected.equals(actual)) {
            return new ScoreOutcome(1, fullScore);
        }
        return new ScoreOutcome(0, BigDecimal.ZERO);
    }

    public static void fillDiagnosis(
            ExamReportVO report,
            List<BizExamQuestion> questions,
            Map<Long, BizExamAnswer> answerMap) {
        Map<String, int[]> typeStats = new LinkedHashMap<String, int[]>();
        Map<Long, int[]> subjectStats = new HashMap<Long, int[]>();
        BigDecimal totalObtained = BigDecimal.ZERO;
        int correct = 0;
        int wrong = 0;
        int pendingEssay = 0;

        for (BizExamQuestion q : questions) {
            BizExamAnswer ans = answerMap.get(q.getQuestionId());
            Integer isCorrect = ans == null ? null : ans.getIsCorrect();
            BigDecimal awarded = ans == null || ans.getScoreAwarded() == null ? BigDecimal.ZERO : ans.getScoreAwarded();
            totalObtained = totalObtained.add(awarded);

            String tKey = QuestionType.fromCode(q.getQuestionType()).getCode();
            int[] tArr = typeStats.computeIfAbsent(tKey, k -> new int[2]);
            Long sKey = q.getSubjectId() == null ? 0L : q.getSubjectId();
            int[] sArr = subjectStats.computeIfAbsent(sKey, k -> new int[2]);

            if (isCorrect == null) {
                pendingEssay++;
            } else {
                tArr[0]++;
                sArr[0]++;
                if (isCorrect == 1) {
                    correct++;
                    tArr[1]++;
                    sArr[1]++;
                } else {
                    wrong++;
                }
            }
        }

        report.setObtainedScore(totalObtained);
        report.setCorrectCount(correct);
        report.setWrongCount(wrong);
        report.setPendingEssayCount(pendingEssay);

        for (Map.Entry<String, int[]> entry : typeStats.entrySet()) {
            ExamReportVO.TypeAccuracyItem item = new ExamReportVO.TypeAccuracyItem();
            item.setQuestionType(entry.getKey());
            item.setTotal(entry.getValue()[0]);
            item.setCorrect(entry.getValue()[1]);
            item.setAccuracyPercent(percent(entry.getValue()[1], entry.getValue()[0]));
            report.getTypeAccuracies().add(item);
        }
        for (Map.Entry<Long, int[]> entry : subjectStats.entrySet()) {
            ExamReportVO.SubjectAccuracyItem item = new ExamReportVO.SubjectAccuracyItem();
            item.setSubjectId(entry.getKey());
            item.setTotal(entry.getValue()[0]);
            item.setCorrect(entry.getValue()[1]);
            item.setAccuracyPercent(percent(entry.getValue()[1], entry.getValue()[0]));
            report.getSubjectAccuracies().add(item);
        }
    }

    private static double percent(int part, int total) {
        if (total <= 0) {
            return 0.0;
        }
        return Math.round((part * 1000.0) / total) / 10.0;
    }
}
