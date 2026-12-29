package com.card.learn.module.ai;

import com.card.learn.module.ai.tutor.support.TutorContextBuilder;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 分学段 AI 私教提示词单元测试（v6.0）。
 */
class StageTutorPromptTest {

    @Test
    void stageInstructionsAdaptToneByStage() {
        assertTrue(TutorContextBuilder.buildStageInstruction("MIDDLE").contains("初中"));
        assertTrue(TutorContextBuilder.buildStageInstruction("high").contains("高中"));
        assertTrue(TutorContextBuilder.buildStageInstruction("COLLEGE").contains("大学"));
        assertTrue(TutorContextBuilder.buildStageInstruction("CERT").contains("考证"));
        assertTrue(TutorContextBuilder.buildStageInstruction("GENERAL").contains("通用"));
        assertTrue(TutorContextBuilder.buildStageInstruction("POSTGRAD").contains("考研"));
    }

    @Test
    void unknownOrNullStageFallsBackToPostgradInstruction() {
        assertTrue(TutorContextBuilder.buildStageInstruction(null).contains("考研"));
        assertTrue(TutorContextBuilder.buildStageInstruction("").contains("考研"));
        assertTrue(TutorContextBuilder.buildStageInstruction("OTHER").contains("考研"));
    }
}
