package com.card.learn.module.learning;

import com.card.learn.module.learning.sprint.ExamRiskPredictor;
import org.junit.jupiter.api.Test;

import java.util.Collections;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class V23SprintRiskTest {

    @Test
    void riskPredictorScoresAndLevelsAccurately() {
        int highRisk = ExamRiskPredictor.computeRiskScore(20.0, 1.0, 3, 5);
        int lowRisk = ExamRiskPredictor.computeRiskScore(0.5, 30.0, 0, 1);
        assertTrue(highRisk > lowRisk);
        assertTrue(highRisk <= 100);
        assertEquals("HIGH", ExamRiskPredictor.toRiskLevel(70));
        assertEquals("MEDIUM", ExamRiskPredictor.toRiskLevel(45));
        assertEquals("LOW", ExamRiskPredictor.toRiskLevel(20));

        ExamRiskPredictor.RiskCardItem item = new ExamRiskPredictor.RiskCardItem();
        item.setCardId(1L);
        item.setRiskLevel("HIGH");
        item.setRiskScore(highRisk);
        item.setRetrievabilityPercent(42.5);
        item.setFailStreak(3);
        item.setFrontContent("TCP 拥塞控制四个阶段");
        item.setBackContent("慢开始、拥塞避免、快重传、快恢复");

        String md = ExamRiskPredictor.buildCheatSheetMarkdown("408 救命讲义", Collections.singletonList(item));
        assertTrue(md.contains("# 408 救命讲义"));
        assertTrue(md.contains("TCP 拥塞控制四个阶段"));
        assertTrue(md.contains("慢开始、拥塞避免、快重传、快恢复"));
    }

    @Test
    void estimatesSprintPackSizeSafely() {
        assertEquals(20, ExamRiskPredictor.estimateSprintPackSize(30, 50));
        assertEquals(8, ExamRiskPredictor.estimateSprintPackSize(30, 8));
        assertEquals(0, ExamRiskPredictor.estimateSprintPackSize(0, 10));
        assertEquals(0, ExamRiskPredictor.estimateSprintPackSize(30, 0));
    }
}
