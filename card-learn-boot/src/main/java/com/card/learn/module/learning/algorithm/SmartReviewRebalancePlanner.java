package com.card.learn.module.learning.algorithm;

import com.card.learn.module.learning.model.vo.DailyLoadVO;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 一键顺延分散（Load Balancer）纯算法：
 * 保留今日 Top dailyCap 张高优卡不动，其余超载卡片在容量约束（每天不超过 dailyCap）下
 * 均匀分配到未来 1..spreadDays 天。
 */
public final class SmartReviewRebalancePlanner {

    private SmartReviewRebalancePlanner() {
    }

    private static final DateTimeFormatter DATE_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd");
    private static final int MIN_SPREAD_DAYS = 1;
    private static final int MAX_SPREAD_DAYS = 30;

    /**
     * 待调度卡片及其优先级
     */
    public static class CardPriority {

        private final Long cardId;
        private final double priorityScore;

        public CardPriority(Long cardId, double priorityScore) {
            this.cardId = cardId;
            this.priorityScore = priorityScore;
        }

        public Long getCardId() {
            return cardId;
        }

        public double getPriorityScore() {
            return priorityScore;
        }
    }

    /**
     * 分散方案
     */
    public static class RebalancePlan {

        private List<Long> keptCardIds = new ArrayList<>();
        /** cardId -> 未来第几天（1..spreadDays） */
        private Map<Long, Integer> moveDayOffsets = new LinkedHashMap<>();
        private List<DailyLoadVO> dailyLoads = new ArrayList<>();

        public List<Long> getKeptCardIds() {
            return keptCardIds;
        }

        public Map<Long, Integer> getMoveDayOffsets() {
            return moveDayOffsets;
        }

        public List<DailyLoadVO> getDailyLoads() {
            return dailyLoads;
        }
    }

    /**
     * 生成分散方案
     *
     * @param dueCards   今日全部到期卡片（含优先级）
     * @param dailyCap   每日复习上限
     * @param spreadDays 分散天数（默认 5，范围 3-7，算法层容错 1-30）
     * @param today      今天日期
     */
    public static RebalancePlan plan(List<CardPriority> dueCards, int dailyCap, int spreadDays, LocalDate today) {
        RebalancePlan plan = new RebalancePlan();
        int cap = Math.max(1, dailyCap);
        int days = Math.max(MIN_SPREAD_DAYS, Math.min(MAX_SPREAD_DAYS, spreadDays));
        LocalDate baseDate = today == null ? LocalDate.now() : today;

        List<CardPriority> sorted = new ArrayList<>();
        if (dueCards != null) {
            for (CardPriority item : dueCards) {
                if (item != null && item.getCardId() != null) {
                    sorted.add(item);
                }
            }
        }
        Collections.sort(sorted, new Comparator<CardPriority>() {
            @Override
            public int compare(CardPriority a, CardPriority b) {
                int cmp = Double.compare(b.getPriorityScore(), a.getPriorityScore());
                if (cmp != 0) {
                    return cmp;
                }
                return a.getCardId().compareTo(b.getCardId());
            }
        });

        int keptCount = Math.min(cap, sorted.size());
        for (int i = 0; i < keptCount; i++) {
            plan.getKeptCardIds().add(sorted.get(i).getCardId());
        }

        // loads[0] = 今日负荷（含今日保留卡片）；loads[1..days] = 未来各天负荷
        int[] loads = new int[days + 1];
        loads[0] = keptCount;

        for (int i = keptCount; i < sorted.size(); i++) {
            CardPriority card = sorted.get(i);
            int bestDay = -1;
            int bestLoad = Integer.MAX_VALUE;
            for (int day = 1; day <= days; day++) {
                if (loads[day] >= cap) {
                    continue;
                }
                if (loads[day] < bestLoad) {
                    bestLoad = loads[day];
                    bestDay = day;
                }
            }
            if (bestDay == -1) {
                // 未来窗口容量已满：卡片保留今日，不强行超载未来各天
                loads[0]++;
                continue;
            }
            loads[bestDay]++;
            plan.getMoveDayOffsets().put(card.getCardId(), Integer.valueOf(bestDay));
        }

        List<DailyLoadVO> dailyLoads = new ArrayList<>();
        for (int offset = 0; offset <= days; offset++) {
            LocalDate date = baseDate.plusDays(offset);
            dailyLoads.add(new DailyLoadVO(date.format(DATE_FORMATTER), Integer.valueOf(offset),
                    Integer.valueOf(loads[offset])));
        }
        plan.getDailyLoads().addAll(dailyLoads);
        return plan;
    }
}
