package com.card.learn.module.learning.roadmap;

import com.card.learn.common.constant.MilestoneStatus;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;

/**
 * 考期驱动的自适应备考排程引擎（v1.9，纯逻辑无 Spring 依赖）
 */
public final class AdaptiveRoadmapPlanner {

    private AdaptiveRoadmapPlanner() {
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ChapterBucket {
        private Long subjectId;
        private Long chapterId;
        private String chapterName;
        private int remainingCards;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class PlannedMilestone {
        private int weekIndex;
        private LocalDate startDate;
        private LocalDate endDate;
        private Long subjectId;
        private Long chapterId;
        private String chapterName;
        private int targetCards;
    }

    @Data
    public static class PlanOutput {
        private int effectiveDays;
        private int totalWeeks;
        private int totalTargetCards;
        private boolean overloaded;
        private int suggestedDailyNewCards;
        private List<PlannedMilestone> milestones = new ArrayList<PlannedMilestone>();
    }

    /**
     * 按考期、冲刺留白、每日新学配额将章节未学卡片分配到周里程碑
     */
    public static PlanOutput buildPlan(LocalDate today,
                                       LocalDate targetExamDate,
                                       int sprintReserveDays,
                                       int dailyNewCards,
                                       List<ChapterBucket> buckets) {
        LocalDate start = today == null ? LocalDate.now() : today;
        int reserve = Math.max(0, Math.min(60, sprintReserveDays));
        int dailyCap = Math.max(5, Math.min(100, dailyNewCards));

        long rawDays = targetExamDate == null ? 90L : ChronoUnit.DAYS.between(start, targetExamDate);
        int effectiveDays = (int) Math.max(7L, rawDays - reserve);
        int totalWeeks = (int) Math.max(1L, (effectiveDays + 6L) / 7L);

        int totalCards = 0;
        if (buckets != null) {
            for (ChapterBucket b : buckets) {
                if (b.getRemainingCards() > 0) {
                    totalCards += b.getRemainingCards();
                }
            }
        }

        PlanOutput out = new PlanOutput();
        out.setEffectiveDays(effectiveDays);
        out.setTotalWeeks(totalWeeks);
        out.setTotalTargetCards(totalCards);

        int totalCapacity = dailyCap * effectiveDays;
        out.setOverloaded(totalCards > totalCapacity);
        out.setSuggestedDailyNewCards(totalCards == 0 ? dailyCap
                : (int) Math.max(5, Math.min(100, (totalCards + effectiveDays - 1) / effectiveDays)));

        if (buckets == null || buckets.isEmpty() || totalCards == 0) {
            return out;
        }

        // 若总卡数超载，自动按周均匀扩展每周容量以保证全部章节都被排入
        int weeklyCapacity = Math.max(dailyCap * 7, (totalCards + totalWeeks - 1) / totalWeeks);
        int currentWeek = 1;
        int usedInWeek = 0;

        for (ChapterBucket bucket : buckets) {
            int left = bucket.getRemainingCards();
            if (left <= 0) {
                continue;
            }
            while (left > 0) {
                int space = weeklyCapacity - usedInWeek;
                if (space <= 0 && currentWeek < totalWeeks) {
                    currentWeek++;
                    usedInWeek = 0;
                    space = weeklyCapacity;
                }
                int assign = (currentWeek == totalWeeks) ? left : Math.min(left, space);
                LocalDate wStart = start.plusDays((long) (currentWeek - 1) * 7L);
                LocalDate wEnd = wStart.plusDays(6L);
                out.getMilestones().add(new PlannedMilestone(
                        currentWeek, wStart, wEnd,
                        bucket.getSubjectId(), bucket.getChapterId(), bucket.getChapterName(), assign));
                usedInWeek += assign;
                left -= assign;
            }
        }
        return out;
    }

    /**
     * 动态评估单个里程碑的推进状态（PENDING / ON_TRACK / BEHIND / COMPLETED）
     */
    public static MilestoneStatus evaluateStatus(LocalDate today,
                                                 LocalDate startDate,
                                                 LocalDate endDate,
                                                 int targetCards,
                                                 int completedCards) {
        if (targetCards <= 0 || completedCards >= targetCards) {
            return MilestoneStatus.COMPLETED;
        }
        if (today.isBefore(startDate)) {
            return MilestoneStatus.PENDING;
        }
        if (today.isAfter(endDate)) {
            return MilestoneStatus.BEHIND;
        }
        long totalDays = Math.max(1L, ChronoUnit.DAYS.between(startDate, endDate) + 1L);
        long passedDays = Math.max(1L, ChronoUnit.DAYS.between(startDate, today) + 1L);
        double timeRatio = Math.min(1.0, (double) passedDays / (double) totalDays);
        double completionRatio = (double) completedCards / (double) targetCards;
        if (timeRatio - completionRatio > 0.20) {
            return MilestoneStatus.BEHIND;
        }
        return MilestoneStatus.ON_TRACK;
    }
}
