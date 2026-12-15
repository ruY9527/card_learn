package com.card.learn.module.learning;

import com.card.learn.module.learning.algorithm.SmartReviewRebalancePlanner;
import com.card.learn.module.learning.algorithm.SmartReviewRebalancePlanner.CardPriority;
import com.card.learn.module.learning.algorithm.SmartReviewRebalancePlanner.RebalancePlan;
import com.card.learn.module.learning.model.vo.DailyLoadVO;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 一键顺延分散（Load Balancer）单元测试：
 * 覆盖不移动今日高优卡、超载均匀分布、容量不足保留今日、排序稳定性。
 */
class SmartReviewRebalanceTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 12, 15);

    private List<CardPriority> buildCards(int count) {
        List<CardPriority> cards = new ArrayList<>();
        for (int i = 1; i <= count; i++) {
            double priority = 100.0 - i * 5.0;
            cards.add(new CardPriority(Long.valueOf(i), priority));
        }
        return cards;
    }

    private int sumLoads(RebalancePlan plan) {
        int sum = 0;
        for (DailyLoadVO load : plan.getDailyLoads()) {
            sum += load.getLoadCount().intValue();
        }
        return sum;
    }

    @Test
    void noOverload_keepsAllCardsTodayWithoutMoves() {
        List<CardPriority> cards = Arrays.asList(
                new CardPriority(1L, 80.0),
                new CardPriority(2L, 60.0),
                new CardPriority(3L, 40.0));

        RebalancePlan plan = SmartReviewRebalancePlanner.plan(cards, 5, 5, TODAY);

        assertEquals(3, plan.getKeptCardIds().size());
        assertTrue(plan.getMoveDayOffsets().isEmpty());
        assertEquals(6, plan.getDailyLoads().size());
        assertEquals("2026-12-15", plan.getDailyLoads().get(0).getDate());
        assertEquals(0, plan.getDailyLoads().get(0).getDayOffset().intValue());
        assertEquals(3, plan.getDailyLoads().get(0).getLoadCount().intValue());
        for (int i = 1; i <= 5; i++) {
            assertEquals(i, plan.getDailyLoads().get(i).getDayOffset().intValue());
            assertEquals("2026-12-" + (15 + i), plan.getDailyLoads().get(i).getDate());
            assertEquals(0, plan.getDailyLoads().get(i).getLoadCount().intValue());
        }
    }

    @Test
    void overload_keepsTopCapTodayAndSpreadsRest() {
        List<CardPriority> cards = buildCards(8);
        RebalancePlan plan = SmartReviewRebalancePlanner.plan(cards, 3, 5, TODAY);

        // Top 3 高优卡保留今日不动
        assertEquals(Arrays.asList(1L, 2L, 3L), plan.getKeptCardIds());
        assertFalse(plan.getMoveDayOffsets().containsKey(1L));
        assertFalse(plan.getMoveDayOffsets().containsKey(2L));
        assertFalse(plan.getMoveDayOffsets().containsKey(3L));

        // 其余 5 张各顺延到未来 1..5 天的某一天
        assertEquals(5, plan.getMoveDayOffsets().size());
        Set<Integer> offsets = new HashSet<>(plan.getMoveDayOffsets().values());
        assertEquals(5, offsets.size());
        for (Integer offset : plan.getMoveDayOffsets().values()) {
            assertTrue(offset.intValue() >= 1 && offset.intValue() <= 5);
        }

        // 未来 5 天每天恰好 1 张，总负荷守恒
        assertEquals(3, plan.getDailyLoads().get(0).getLoadCount().intValue());
        for (int i = 1; i <= 5; i++) {
            assertEquals(1, plan.getDailyLoads().get(i).getLoadCount().intValue());
        }
        assertEquals(8, sumLoads(plan));
    }

    @Test
    void overload_balancesEvenlyAcrossFutureDays() {
        // 12 张卡，上限 3，分散 3 天：保留 3 张，其余 9 张恰好每天 3 张填满
        List<CardPriority> cards = buildCards(12);
        RebalancePlan plan = SmartReviewRebalancePlanner.plan(cards, 3, 3, TODAY);

        assertEquals(3, plan.getKeptCardIds().size());
        assertEquals(9, plan.getMoveDayOffsets().size());
        assertEquals(4, plan.getDailyLoads().size());
        for (int i = 0; i <= 3; i++) {
            assertEquals(3, plan.getDailyLoads().get(i).getLoadCount().intValue());
        }
        assertEquals(12, sumLoads(plan));
    }

    @Test
    void insufficientFutureCapacity_keepsRemainderToday() {
        // 20 张卡，上限 3，分散 3 天：未来容量 9 张，剩余 8 张只能退回今日
        List<CardPriority> cards = buildCards(20);
        RebalancePlan plan = SmartReviewRebalancePlanner.plan(cards, 3, 3, TODAY);

        assertEquals(3, plan.getKeptCardIds().size());
        assertEquals(9, plan.getMoveDayOffsets().size());
        assertEquals(11, plan.getDailyLoads().get(0).getLoadCount().intValue());
        for (int i = 1; i <= 3; i++) {
            int load = plan.getDailyLoads().get(i).getLoadCount().intValue();
            assertTrue(load <= 3);
            assertEquals(3, load);
        }
        assertEquals(20, sumLoads(plan));
    }

    @Test
    void equalPriority_tieBreaksByCardIdAscending() {
        List<CardPriority> cards = Arrays.asList(
                new CardPriority(5L, 80.0),
                new CardPriority(2L, 80.0),
                new CardPriority(9L, 80.0),
                new CardPriority(1L, 10.0));

        RebalancePlan plan = SmartReviewRebalancePlanner.plan(cards, 2, 3, TODAY);

        assertEquals(Arrays.asList(2L, 5L), plan.getKeptCardIds());
        assertEquals(Integer.valueOf(1), plan.getMoveDayOffsets().get(9L));
        assertEquals(Integer.valueOf(2), plan.getMoveDayOffsets().get(1L));
        assertFalse(plan.getMoveDayOffsets().containsKey(2L));
        assertFalse(plan.getMoveDayOffsets().containsKey(5L));
    }

    @Test
    void lowPriorityCardsAreMovedHighPriorityKept() {
        List<CardPriority> cards = Arrays.asList(
                new CardPriority(11L, 95.0),
                new CardPriority(12L, 85.0),
                new CardPriority(13L, 20.0),
                new CardPriority(14L, 30.0));
        RebalancePlan plan = SmartReviewRebalancePlanner.plan(cards, 2, 3, TODAY);

        assertEquals(Arrays.asList(11L, 12L), plan.getKeptCardIds());
        assertTrue(plan.getMoveDayOffsets().containsKey(14L));
        assertTrue(plan.getMoveDayOffsets().containsKey(13L));
    }

    @Test
    void emptyOrNullInput_returnsZeroLoads() {
        RebalancePlan emptyPlan = SmartReviewRebalancePlanner.plan(Collections.<CardPriority>emptyList(), 3, 5, TODAY);
        assertEquals(0, emptyPlan.getKeptCardIds().size());
        assertTrue(emptyPlan.getMoveDayOffsets().isEmpty());
        assertEquals(6, emptyPlan.getDailyLoads().size());
        for (DailyLoadVO load : emptyPlan.getDailyLoads()) {
            assertEquals(0, load.getLoadCount().intValue());
        }

        RebalancePlan nullPlan = SmartReviewRebalancePlanner.plan(null, 3, 5, TODAY);
        assertEquals(6, nullPlan.getDailyLoads().size());
        assertEquals(0, sumLoads(nullPlan));
    }

    @Test
    void nullCardEntries_areFilteredOut() {
        List<CardPriority> cards = new ArrayList<>();
        cards.add(null);
        cards.add(new CardPriority(null, 90.0));
        cards.add(new CardPriority(1L, 50.0));

        RebalancePlan plan = SmartReviewRebalancePlanner.plan(cards, 5, 5, TODAY);
        assertEquals(Arrays.asList(1L), plan.getKeptCardIds());
        assertEquals(1, sumLoads(plan));
    }

    @Test
    void spreadDaysAndCap_areClampedToSafeRange() {
        List<CardPriority> cards = buildCards(5);

        // spreadDays 0 -> 至少 1 天（loads 长度 2）；100 -> 最多 30 天（loads 长度 31）
        RebalancePlan minPlan = SmartReviewRebalancePlanner.plan(cards, 2, 0, TODAY);
        assertEquals(2, minPlan.getDailyLoads().size());
        RebalancePlan maxPlan = SmartReviewRebalancePlanner.plan(cards, 2, 100, TODAY);
        assertEquals(31, maxPlan.getDailyLoads().size());

        // dailyCap 0 -> 至少保留 1 张；未来 3 天各 1 张容量已满，剩余 1 张退回今日
        RebalancePlan capPlan = SmartReviewRebalancePlanner.plan(cards, 0, 3, TODAY);
        assertEquals(1, capPlan.getKeptCardIds().size());
        assertEquals(3, capPlan.getMoveDayOffsets().size());
        assertEquals(2, capPlan.getDailyLoads().get(0).getLoadCount().intValue());
        assertEquals(5, sumLoads(capPlan));
    }
}
