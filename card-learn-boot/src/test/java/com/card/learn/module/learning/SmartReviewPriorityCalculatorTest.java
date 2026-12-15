package com.card.learn.module.learning;

import com.card.learn.module.learning.algorithm.SmartReviewPriorityCalculator;
import com.card.learn.module.learning.algorithm.SmartReviewPriorityCalculator.PriorityInput;
import com.card.learn.module.learning.algorithm.SmartReviewPriorityCalculator.PriorityResult;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * 智能复习四维优先级计算器单元测试：
 * 覆盖遗忘超期、薄弱连续重来、难度、冲刺紧迫度边界与综合权重公式。
 */
class SmartReviewPriorityCalculatorTest {

    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 15, 12, 0, 0);

    // ==================== S_overdue 遗忘超期风险 ====================

    @Test
    void overdue_justDue_returnsMaxNotDueScore() {
        // 刚到期（未超期）时未超期分达到上限 30
        double score = SmartReviewPriorityCalculator.calculateOverdueScore(NOW, 5, NOW);
        assertEquals(30.0, score, 0.001);
    }

    @Test
    void overdue_halfwayThroughInterval_returnsHalfOfNotDueScore() {
        // interval=10 天，还有 5 天到期 -> 已过间隔 50% -> 15
        double score = SmartReviewPriorityCalculator.calculateOverdueScore(NOW.plusDays(5), 10, NOW);
        assertEquals(15.0, score, 0.001);
    }

    @Test
    void overdue_farBeforeDue_returnsZero() {
        assertEquals(0.0, SmartReviewPriorityCalculator.calculateOverdueScore(NOW.plusDays(20), 10, NOW), 0.001);
        assertEquals(0.0, SmartReviewPriorityCalculator.calculateOverdueScore(NOW.plusDays(5), null, NOW), 0.001);
    }

    @Test
    void overdue_afterDue_usesBasePlusExtraByRatio() {
        // 超期 2 天，上次间隔 4 天 -> 50 + 50 * 2 / 4 = 75
        double score = SmartReviewPriorityCalculator.calculateOverdueScore(NOW.minusDays(2), 4, NOW);
        assertEquals(75.0, score, 0.001);
    }

    @Test
    void overdue_farOverdue_cappedAt100() {
        // 超期 10 天，间隔 2 天 -> 50 + 250 = 300 -> 钳位 100
        double score = SmartReviewPriorityCalculator.calculateOverdueScore(NOW.minusDays(10), 2, NOW);
        assertEquals(100.0, score, 0.001);
    }

    @Test
    void overdue_nullNextReviewTime_returnsZero() {
        assertEquals(0.0, SmartReviewPriorityCalculator.calculateOverdueScore(null, 5, NOW), 0.001);
    }

    @Test
    void overdueDays_floorsToComplete24Hours() {
        assertEquals(0L, SmartReviewPriorityCalculator.calculateOverdueDays(NOW.minusHours(23), NOW));
        assertEquals(1L, SmartReviewPriorityCalculator.calculateOverdueDays(NOW.minusHours(24), NOW));
        assertEquals(1L, SmartReviewPriorityCalculator.calculateOverdueDays(NOW.minusHours(47), NOW));
        assertEquals(2L, SmartReviewPriorityCalculator.calculateOverdueDays(NOW.minusHours(48), NOW));
        assertEquals(0L, SmartReviewPriorityCalculator.calculateOverdueDays(NOW.plusHours(1), NOW));
        assertEquals(0L, SmartReviewPriorityCalculator.calculateOverdueDays(null, NOW));
    }

    // ==================== S_weak 薄弱与连续失败风险 ====================

    @Test
    void weak_noRiskFactor_returnsZero() {
        assertEquals(0.0, SmartReviewPriorityCalculator.calculateWeakScore(0, false, 2.5), 0.001);
        assertEquals(0.0, SmartReviewPriorityCalculator.calculateWeakScore(null, false, null), 0.001);
        assertEquals(0.0, SmartReviewPriorityCalculator.calculateWeakScore(-2, false, 2.5), 0.001);
    }

    @Test
    void weak_failStreakWeighted25Each() {
        assertEquals(25.0, SmartReviewPriorityCalculator.calculateWeakScore(1, false, 2.5), 0.001);
        assertEquals(50.0, SmartReviewPriorityCalculator.calculateWeakScore(2, false, 2.5), 0.001);
        assertEquals(100.0, SmartReviewPriorityCalculator.calculateWeakScore(4, false, 2.5), 0.001);
        assertEquals(100.0, SmartReviewPriorityCalculator.calculateWeakScore(9, false, 2.5), 0.001);
    }

    @Test
    void weak_activeWeakPointAndLowEaseAddBonus() {
        assertEquals(30.0, SmartReviewPriorityCalculator.calculateWeakScore(0, true, 2.5), 0.001);
        assertEquals(20.0, SmartReviewPriorityCalculator.calculateWeakScore(0, false, 1.9), 0.001);
        // easeFactor 恰好 2.0 不加分（严格小于 2.0 才加）
        assertEquals(0.0, SmartReviewPriorityCalculator.calculateWeakScore(0, false, 2.0), 0.001);
        assertEquals(50.0, SmartReviewPriorityCalculator.calculateWeakScore(0, true, 1.9), 0.001);
        assertEquals(75.0, SmartReviewPriorityCalculator.calculateWeakScore(1, true, 1.8), 0.001);
        assertEquals(100.0, SmartReviewPriorityCalculator.calculateWeakScore(3, true, 1.8), 0.001);
    }

    // ==================== S_difficulty 卡片难度 ====================

    @Test
    void difficulty_scalesAndClamps() {
        assertEquals(20.0, SmartReviewPriorityCalculator.calculateDifficultyScore(1), 0.001);
        assertEquals(60.0, SmartReviewPriorityCalculator.calculateDifficultyScore(3), 0.001);
        assertEquals(100.0, SmartReviewPriorityCalculator.calculateDifficultyScore(5), 0.001);
        assertEquals(20.0, SmartReviewPriorityCalculator.calculateDifficultyScore(null), 0.001);
        assertEquals(20.0, SmartReviewPriorityCalculator.calculateDifficultyScore(0), 0.001);
        assertEquals(100.0, SmartReviewPriorityCalculator.calculateDifficultyScore(9), 0.001);
    }

    // ==================== S_sprint 冲刺紧迫度 ====================

    @Test
    void sprint_thresholds() {
        assertEquals(100.0, SmartReviewPriorityCalculator.calculateSprintScore(0), 0.001);
        assertEquals(100.0, SmartReviewPriorityCalculator.calculateSprintScore(30), 0.001);
        assertEquals(65.0, SmartReviewPriorityCalculator.calculateSprintScore(31), 0.001);
        assertEquals(65.0, SmartReviewPriorityCalculator.calculateSprintScore(90), 0.001);
        assertEquals(30.0, SmartReviewPriorityCalculator.calculateSprintScore(91), 0.001);
        // 未配置冲刺（null）按 30 处理
        assertEquals(30.0, SmartReviewPriorityCalculator.calculateSprintScore(null), 0.001);
    }

    // ==================== 风险等级 ====================

    @Test
    void riskLevel_thresholds() {
        assertEquals(SmartReviewPriorityCalculator.RISK_HIGH,
                SmartReviewPriorityCalculator.resolveRiskLevel(70.0));
        assertEquals(SmartReviewPriorityCalculator.RISK_MEDIUM,
                SmartReviewPriorityCalculator.resolveRiskLevel(69.99));
        assertEquals(SmartReviewPriorityCalculator.RISK_MEDIUM,
                SmartReviewPriorityCalculator.resolveRiskLevel(45.0));
        assertEquals(SmartReviewPriorityCalculator.RISK_LOW,
                SmartReviewPriorityCalculator.resolveRiskLevel(44.99));
        assertEquals(SmartReviewPriorityCalculator.RISK_LOW,
                SmartReviewPriorityCalculator.resolveRiskLevel(0.0));
    }

    // ==================== 综合公式 ====================

    @Test
    void calculate_combinesFourDimensionsByWeight() {
        PriorityInput input = new PriorityInput();
        input.setNextReviewTime(NOW.minusDays(3));
        input.setLastReviewInterval(3);
        input.setFailStreak(1);
        input.setEaseFactor(1.8);
        input.setActiveWeakPoint(Boolean.TRUE);
        input.setDifficultyLevel(4);
        input.setDaysToExam(60);

        PriorityResult result = SmartReviewPriorityCalculator.calculate(input, NOW);
        // overdue=100, weak=25+30+20=75, difficulty=80, sprint=65
        // 0.40*100 + 0.25*75 + 0.15*80 + 0.20*65 = 40 + 18.75 + 12 + 13 = 83.75
        assertEquals(100.0, result.getOverdueScore(), 0.001);
        assertEquals(75.0, result.getWeakScore(), 0.001);
        assertEquals(80.0, result.getDifficultyScore(), 0.001);
        assertEquals(65.0, result.getSprintScore(), 0.001);
        assertEquals(3L, result.getOverdueDays());
        assertEquals(83.75, result.getPriorityScore(), 0.001);
        assertEquals(SmartReviewPriorityCalculator.RISK_HIGH, result.getRiskLevel());
    }

    @Test
    void calculate_clampsAt100ForExtremeInputs() {
        PriorityInput input = new PriorityInput();
        input.setNextReviewTime(NOW.minusDays(30));
        input.setLastReviewInterval(1);
        input.setFailStreak(5);
        input.setEaseFactor(1.5);
        input.setActiveWeakPoint(Boolean.TRUE);
        input.setDifficultyLevel(5);
        input.setDaysToExam(1);

        PriorityResult result = SmartReviewPriorityCalculator.calculate(input, NOW);
        assertEquals(100.0, result.getPriorityScore(), 0.001);
        assertEquals(SmartReviewPriorityCalculator.RISK_HIGH, result.getRiskLevel());
    }

    @Test
    void calculate_roundsToTwoDecimals() {
        PriorityInput input = new PriorityInput();
        input.setNextReviewTime(NOW.minusDays(1));
        input.setLastReviewInterval(3);
        input.setFailStreak(0);
        input.setDifficultyLevel(3);
        input.setDaysToExam(null);

        PriorityResult result = SmartReviewPriorityCalculator.calculate(input, NOW);
        // overdue=50+50/3=66.6667, difficulty=60, sprint=30
        // 0.4*66.6667 + 0.15*60 + 0.2*30 = 26.6667 + 9 + 6 = 41.67
        assertEquals(41.67, result.getPriorityScore(), 0.001);
        assertEquals(SmartReviewPriorityCalculator.RISK_LOW, result.getRiskLevel());
    }

    @Test
    void calculate_nullInput_fallsBackToDefaults() {
        PriorityResult result = SmartReviewPriorityCalculator.calculate(null, NOW);
        // overdue=0, weak=0, difficulty 默认 1 -> 20, sprint 未配置 -> 30
        // 0.15*20 + 0.20*30 = 3 + 6 = 9
        assertEquals(9.0, result.getPriorityScore(), 0.001);
        assertEquals(0L, result.getOverdueDays());
        assertEquals(SmartReviewPriorityCalculator.RISK_LOW, result.getRiskLevel());
    }
}
