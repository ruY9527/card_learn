package com.card.learn.module.learning.algorithm;

import lombok.Data;

import java.util.ArrayList;
import java.util.List;

/**
 * 备考就绪度指数纯计算组件（v2.9，无 Spring / 数据库依赖）
 * <p>融合 FSRS 记忆保留率 35% + 路线图按期度 25% + 模考正确率趋势 25% + 近 7 天专注一致性 15%，
 * 输出 0-100 总分、分项得分与提分优先级建议。</p>
 */
public final class ExamReadinessCalculator {

    public static final double WEIGHT_FSRS = 0.35;
    public static final double WEIGHT_ROADMAP = 0.25;
    public static final double WEIGHT_EXAM = 0.25;
    public static final double WEIGHT_FOCUS = 0.15;

    private ExamReadinessCalculator() {
    }

    @Data
    public static class ReadinessInputs {
        /** FSRS 记忆保留率均值（0-100） */
        private double fsrsRetentionScore;
        /** 路线图按期度（0-100） */
        private double roadmapOnScheduleScore;
        /** 模考得分/正确率趋势（0-100） */
        private double examTrendScore;
        /** 近 7 天专注一致性（0-100） */
        private double focusConsistencyScore;
    }

    @Data
    public static class ReadinessResult {
        private int totalScore;
        private double fsrsScore;
        private double roadmapScore;
        private double examScore;
        private double focusScore;
        private String level;
        private String priorityDimension;
        private String prioritySuggestion;
        private List<String> suggestions = new ArrayList<String>();
    }

    public static ReadinessResult calculate(ReadinessInputs inputs) {
        ReadinessInputs safe = inputs == null ? new ReadinessInputs() : inputs;
        double fsrs = clamp(safe.getFsrsRetentionScore());
        double roadmap = clamp(safe.getRoadmapOnScheduleScore());
        double exam = clamp(safe.getExamTrendScore());
        double focus = clamp(safe.getFocusConsistencyScore());

        double raw = fsrs * WEIGHT_FSRS + roadmap * WEIGHT_ROADMAP
                + exam * WEIGHT_EXAM + focus * WEIGHT_FOCUS;
        int total = (int) Math.round(raw);

        ReadinessResult result = new ReadinessResult();
        result.setTotalScore(total);
        result.setFsrsScore(round1(fsrs));
        result.setRoadmapScore(round1(roadmap));
        result.setExamScore(round1(exam));
        result.setFocusScore(round1(focus));
        result.setLevel(levelOf(total));

        String[] names = new String[] { "FSRS 记忆保留率", "路线图按期度", "模考正确率趋势", "近 7 天专注一致性" };
        double[] values = new double[] { fsrs, roadmap, exam, focus };
        String[] tips = new String[] {
                "优先复习高危遗忘卡片，按 FSRS 推荐间隔巩固记忆稳定性",
                "按路线图里程碑补齐落后章节，适当调低每日新卡量",
                "增加限时真题模考并复盘错题，重点攻克简答采分点",
                "保持每天至少 1 个 25 分钟专注番茄钟，稳定学习节奏"
        };
        int minIdx = 0;
        for (int i = 1; i < values.length; i++) {
            if (values[i] < values[minIdx]) {
                minIdx = i;
            }
        }
        result.setPriorityDimension(names[minIdx]);
        result.setPrioritySuggestion(tips[minIdx]);
        List<String> suggestions = new ArrayList<String>();
        for (int i = 0; i < values.length; i++) {
            if (values[i] < 70.0) {
                suggestions.add(names[i] + "偏低：" + tips[i]);
            }
        }
        if (suggestions.isEmpty()) {
            suggestions.add("各项指标均衡，保持当前节奏并加强高阶真题演练");
        }
        result.setSuggestions(suggestions);
        return result;
    }

    private static String levelOf(int total) {
        if (total >= 85) return "冲刺就绪";
        if (total >= 70) return "稳步提升";
        if (total >= 55) return "基础巩固";
        return "起步加速";
    }

    private static double clamp(double value) {
        if (Double.isNaN(value) || Double.isInfinite(value)) {
            return 0.0;
        }
        return Math.max(0.0, Math.min(100.0, value));
    }

    private static double round1(double value) {
        return Math.round(value * 10.0) / 10.0;
    }
}
