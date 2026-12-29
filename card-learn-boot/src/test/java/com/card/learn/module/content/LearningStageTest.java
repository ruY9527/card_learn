package com.card.learn.module.content;

import com.card.learn.module.content.model.enums.LearningStage;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 全学段枚举单元测试（v6.0）。
 */
class LearningStageTest {

    @Test
    void orderedListContainsAllSixStages() {
        List<LearningStage> stages = LearningStage.orderedList();
        assertEquals(6, stages.size());
        assertEquals(LearningStage.MIDDLE, stages.get(0));
        assertEquals(LearningStage.GENERAL, stages.get(5));
    }

    @Test
    void fromCodeIsCaseInsensitiveAndHandlesInvalidValues() {
        assertEquals(LearningStage.MIDDLE, LearningStage.fromCode("middle"));
        assertEquals(LearningStage.HIGH, LearningStage.fromCode(" High "));
        assertEquals(LearningStage.COLLEGE, LearningStage.fromCode("COLLEGE"));
        assertNull(LearningStage.fromCode(""));
        assertNull(LearningStage.fromCode(null));
        assertNull(LearningStage.fromCode("UNKNOWN_STAGE"));
    }

    @Test
    void fromCodeOrDefaultFallsBackToPostgrad() {
        assertEquals(LearningStage.POSTGRAD, LearningStage.fromCodeOrDefault(null));
        assertEquals(LearningStage.POSTGRAD, LearningStage.fromCodeOrDefault("invalid"));
        assertEquals(LearningStage.CERT, LearningStage.fromCodeOrDefault("cert"));
    }

    @Test
    void isValidCodeReflectsSupportedStages() {
        assertTrue(LearningStage.isValidCode("MIDDLE"));
        assertTrue(LearningStage.isValidCode("high"));
        assertFalse(LearningStage.isValidCode("PRIMARY"));
    }
}
