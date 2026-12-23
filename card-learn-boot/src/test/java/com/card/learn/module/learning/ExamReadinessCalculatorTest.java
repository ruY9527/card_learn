package com.card.learn.module.learning;

import com.card.learn.module.learning.algorithm.ExamReadinessCalculator;
import com.card.learn.module.learning.algorithm.ExamReadinessCalculator.ReadinessInputs;
import com.card.learn.module.learning.algorithm.ExamReadinessCalculator.ReadinessResult;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * v2.9 ExamReadinessCalculator 纯计算单测：权重融合、边界钳位与提分优先级
 */
class ExamReadinessCalculatorTest {

    @Test
    void weightedFusionMatchesExpectedScore() {
        ReadinessInputs inputs = new ReadinessInputs();
        inputs.setFsrsRetentionScore(90.0);
        inputs.setRoadmapOnScheduleScore(80.0);
        inputs.setExamTrendScore(70.0);
        inputs.setFocusConsistencyScore(60.0);
        // 90*0.35 + 80*0.25 + 70*0.25 + 60*0.15 = 31.5 + 20 + 17.5 + 9 = 78
        ReadinessResult result = ExamReadinessCalculator.calculate(inputs);
        assertEquals(78, result.getTotalScore());
        assertEquals(90.0, result.getFsrsScore());
        assertEquals("稳步提升", result.getLevel());
        assertEquals("近 7 天专注一致性", result.getPriorityDimension());
    }

    @Test
    void clampsOutOfRangeScoresAndHandlesNull() {
        ReadinessInputs inputs = new ReadinessInputs();
        inputs.setFsrsRetentionScore(150.0);
        inputs.setRoadmapOnScheduleScore(-20.0);
        inputs.setExamTrendScore(Double.NaN);
        inputs.setFocusConsistencyScore(200.0);
        ReadinessResult result = ExamReadinessCalculator.calculate(inputs);
        assertEquals(100.0, result.getFsrsScore());
        assertEquals(0.0, result.getRoadmapScore());
        assertEquals(0.0, result.getExamScore());
        assertEquals(100.0, result.getFocusScore());
        assertEquals(50, result.getTotalScore());
        assertEquals("起步加速", result.getLevel());
        assertTrue(result.getSuggestions().size() >= 2);

        ReadinessResult empty = ExamReadinessCalculator.calculate(null);
        assertEquals(0, empty.getTotalScore());
    }

    @Test
    void highReadinessGivesBalancedSuggestion() {
        ReadinessInputs inputs = new ReadinessInputs();
        inputs.setFsrsRetentionScore(92.0);
        inputs.setRoadmapOnScheduleScore(90.0);
        inputs.setExamTrendScore(88.0);
        inputs.setFocusConsistencyScore(95.0);
        ReadinessResult result = ExamReadinessCalculator.calculate(inputs);
        assertEquals("冲刺就绪", result.getLevel());
        assertEquals(1, result.getSuggestions().size());
        assertTrue(result.getSuggestions().get(0).contains("各项指标均衡"));
    }
}
