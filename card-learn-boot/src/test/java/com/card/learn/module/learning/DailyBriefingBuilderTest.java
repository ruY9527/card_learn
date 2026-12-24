package com.card.learn.module.learning;

import com.card.learn.module.learning.briefing.DailyBriefingBuilder;
import com.card.learn.module.learning.model.vo.DailyBriefingVO;
import com.card.learn.module.learning.sprint.ExamRiskPredictor;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * v3.3 每日备考晨报纯聚合单测
 */
class DailyBriefingBuilderTest {

    private ExamRiskPredictor.RiskCardItem riskItem(long cardId, int score, String level) {
        ExamRiskPredictor.RiskCardItem item = new ExamRiskPredictor.RiskCardItem();
        item.setCardId(cardId);
        item.setSubjectId(1L);
        item.setFrontContent("考点 " + cardId);
        item.setRiskScore(score);
        item.setRiskLevel(level);
        item.setFailStreak(3);
        return item;
    }

    @Test
    void aggregatesActiveRoadmapAndTopThreeHighRisk() {
        LocalDate today = LocalDate.of(2026, 12, 24);
        List<ExamRiskPredictor.RiskCardItem> items = new ArrayList<ExamRiskPredictor.RiskCardItem>();
        items.add(riskItem(1L, 70, "HIGH"));
        items.add(riskItem(2L, 90, "HIGH"));
        items.add(riskItem(3L, 80, "HIGH"));
        items.add(riskItem(4L, 85, "HIGH"));
        items.add(riskItem(5L, 95, "MEDIUM"));

        DailyBriefingVO vo = DailyBriefingBuilder.build(today, true, "408 冲刺路线图", 42L,
                18, 12, 7, 5, items);
        assertEquals("2026-12-24", vo.getDate());
        assertTrue(vo.isHasActiveRoadmap());
        assertEquals("408 冲刺路线图", vo.getRoadmapTitle());
        assertEquals(42L, vo.getDaysToExam());
        assertEquals(18, vo.getTodayDueReviewCount());
        assertEquals(12, vo.getTodayNewCardCount());
        assertEquals(7, vo.getRecentWrongCount());
        assertEquals(5, vo.getCurrentStreak());
        assertEquals(3, vo.getHighRiskCards().size());
        // 仅保留 HIGH，按 riskScore 降序：2(90) > 4(85) > 3(80)，MEDIUM 5(95) 被排除
        assertEquals(2L, vo.getHighRiskCards().get(0).getCardId());
        assertEquals(4L, vo.getHighRiskCards().get(1).getCardId());
        assertEquals(3L, vo.getHighRiskCards().get(2).getCardId());
        assertTrue(vo.getAdvice().contains("抢救 3 张高危卡"));
        assertTrue(vo.getAdvice().contains("18 张到期复习"));
    }

    @Test
    void fallbackWithoutActiveRoadmapAndEmptyData() {
        DailyBriefingVO vo = DailyBriefingBuilder.build(LocalDate.of(2026, 12, 24),
                false, null, null, 0, 0, 0, 0, null);
        assertFalse(vo.isHasActiveRoadmap());
        assertEquals("", vo.getRoadmapTitle());
        assertEquals(0L, vo.getDaysToExam());
        assertEquals(0, vo.getTodayDueReviewCount());
        assertEquals(0, vo.getTodayNewCardCount());
        assertEquals(0, vo.getRecentWrongCount());
        assertEquals(0, vo.getCurrentStreak());
        assertTrue(vo.getHighRiskCards().isEmpty());
        assertTrue(vo.getAdvice().contains("任务已全部清空"));
    }

    @Test
    void advicePriorityWithoutHighRiskCards() {
        LocalDate today = LocalDate.of(2026, 12, 24);

        DailyBriefingVO dueFirst = DailyBriefingBuilder.build(today, true, "路线图", 10L,
                9, 4, 3, 2, null);
        assertTrue(dueFirst.getAdvice().contains("9 张到期复习"));
        assertTrue(dueFirst.getAdvice().contains("新学 4 张"));

        DailyBriefingVO newFirst = DailyBriefingBuilder.build(today, true, "路线图", 10L,
                0, 6, 3, 2, null);
        assertTrue(newFirst.getAdvice().contains("推进 6 张路线图新学卡片"));

        DailyBriefingVO wrongFirst = DailyBriefingBuilder.build(today, false, null, null,
                0, 0, 5, 0, null);
        assertTrue(wrongFirst.getAdvice().contains("5 张错题"));
    }
}
