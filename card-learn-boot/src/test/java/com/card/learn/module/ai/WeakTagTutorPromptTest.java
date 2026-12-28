package com.card.learn.module.ai;

import com.card.learn.module.ai.tutor.support.TutorContextBuilder;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * v4.8 AI 薄弱标签特训开场提示构造单测
 */
class WeakTagTutorPromptTest {

    @Test
    void formatsNormalTagStats() {
        String msg = TutorContextBuilder.buildWeakTagStarterMessage("TCP拥塞控制", 5, 37.5);
        assertTrue(msg.contains("TCP拥塞控制"));
        assertTrue(msg.contains("5 张"));
        assertTrue(msg.contains("37.5%"));
    }

    @Test
    void fallsBackForBlankTag() {
        String msg = TutorContextBuilder.buildWeakTagStarterMessage("   ", null, null);
        assertTrue(msg.contains("当前薄弱考点"));
        assertTrue(msg.contains("0 张"));
        assertTrue(msg.contains("0.0%"));
    }

    @Test
    void clampsMasteryRateToValidBounds() {
        String low = TutorContextBuilder.buildWeakTagStarterMessage("死锁", -3, -12.0);
        assertTrue(low.contains("0 张"));
        assertTrue(low.contains("0.0%"));

        String high = TutorContextBuilder.buildWeakTagStarterMessage("死锁", 2, 180.0);
        assertTrue(high.contains("100.0%"));
    }

    @Test
    void truncatesOverlongTagName() {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < 60; i++) {
            sb.append('A');
        }
        String msg = TutorContextBuilder.buildWeakTagStarterMessage(sb.toString(), 1, 20.0);
        int start = msg.indexOf('「') + 1;
        int end = msg.indexOf('」');
        assertEquals(TutorContextBuilder.MAX_TAG_NAME_LENGTH, msg.substring(start, end).length());
        assertFalse(msg.isEmpty());
    }
}
