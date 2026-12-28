package com.card.learn.module.learning.sprint;

import com.card.learn.module.learning.algorithm.FsrsAlgorithm;
import lombok.Data;

import java.io.Serializable;
import java.util.List;

/**
 * 考前失分风险评估与救命速查讲义生成纯计算引擎（v2.3）
 */
public final class ExamRiskPredictor {

    private ExamRiskPredictor() {
    }

    @Data
    public static class RiskCardItem implements Serializable {
        private static final long serialVersionUID = 1L;
        private Long cardId;
        private Long subjectId;
        private String frontContent;
        private String backContent;
        private int riskScore;
        private String riskLevel;
        private double retrievabilityPercent;
        private int failStreak;
    }

    /**
     * 综合计算单卡考前失分风险分（0-100）：
     * 遗忘风险(0-50) + 连续失败风险(0-30) + 难度权重(0-20)
     */
    public static int computeRiskScore(double elapsedDays, double stability, int failStreak, int difficultyLevel) {
        double safeS = Math.max(0.2, stability);
        double r = FsrsAlgorithm.retrievability(Math.max(0.0, elapsedDays), safeS);
        double forgetRisk = (1.0 - r) * 50.0;
        double streakRisk = Math.min(30.0, Math.max(0, failStreak) * 10.0);
        int clampedDiff = Math.max(1, Math.min(5, difficultyLevel));
        double diffRisk = clampedDiff * 4.0;
        int total = (int) Math.round(forgetRisk + streakRisk + diffRisk);
        return Math.max(0, Math.min(100, total));
    }

    public static String toRiskLevel(int riskScore) {
        if (riskScore >= 65) {
            return "HIGH";
        }
        if (riskScore >= 40) {
            return "MEDIUM";
        }
        return "LOW";
    }

    /** 生成可打印/可导入 Obsidian 的 Markdown 考前速查讲义 */
    public static String buildCheatSheetMarkdown(String title, List<RiskCardItem> items) {
        StringBuilder sb = new StringBuilder();
        sb.append("# ").append(title == null || title.trim().isEmpty() ? "考前高危考点速查讲义" : title.trim()).append("\n\n");
        if (items == null || items.isEmpty()) {
            sb.append("> 当前暂无高危遗忘考点，继续保持复习节奏！\n");
            return sb.toString();
        }
        sb.append("共整理 **").append(items.size()).append("** 个重点抢救考点（按考前失分风险降序）：\n\n");
        int idx = 1;
        for (RiskCardItem item : items) {
            sb.append("## ").append(idx++).append(". [").append(item.getRiskLevel())
                    .append(" · 风险分 ").append(item.getRiskScore()).append("] ")
                    .append(cleanLine(item.getFrontContent())).append("\n\n");
            sb.append("- **当前记忆保留率**：").append(item.getRetrievabilityPercent()).append("%")
                    .append(" | **连续不熟**：").append(item.getFailStreak()).append(" 次\n");
            if (item.getBackContent() != null && !item.getBackContent().trim().isEmpty()) {
                sb.append("- **核心答案**：").append(cleanLine(item.getBackContent())).append("\n");
            }
            sb.append("\n---\n\n");
        }
        return sb.toString();
    }

    /** 按冲刺分钟数估算建议突击卡片数（v4.9，默认约 1.5 分钟/张，钳位至可用数量） */
    public static int estimateSprintPackSize(int minutes, int availableCount) {
        if (minutes <= 0 || availableCount <= 0) {
            return 0;
        }
        int estimated = (int) Math.max(1, Math.round(minutes / 1.5));
        return Math.min(availableCount, estimated);
    }

    private static String cleanLine(String raw) {
        return com.card.learn.common.util.TextFormatUtil.singleLine(raw);
    }
}
