package com.card.learn.module.learning.plaza;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * 公开卡组广场热度评分与均分重算纯计算组件（v2.1）
 */
public final class DeckPlazaScorer {

    private DeckPlazaScorer() {
    }

    public static double computeHotScore(
            Integer cloneCount, Integer subscriberCount, BigDecimal ratingAvg, Integer ratingCount) {
        int clones = cloneCount == null ? 0 : Math.max(0, cloneCount);
        int subs = subscriberCount == null ? 0 : Math.max(0, subscriberCount);
        double avg = ratingAvg == null ? 0.0 : ratingAvg.doubleValue();
        int rCount = ratingCount == null ? 0 : Math.max(0, ratingCount);
        double raw = clones * 2.0 + subs * 3.0 + avg * rCount * 1.5;
        return Math.round(raw * 100.0) / 100.0;
    }

    public static BigDecimal recomputeAverage(
            BigDecimal currentAvg, int currentCount, Integer previousUserRating, int newRating) {
        double avg = currentAvg == null ? 0.0 : currentAvg.doubleValue();
        double total = avg * Math.max(0, currentCount);
        int nextCount = Math.max(0, currentCount);
        if (previousUserRating != null && previousUserRating >= 1 && previousUserRating <= 5) {
            total = total - previousUserRating + newRating;
        } else {
            total = total + newRating;
            nextCount++;
        }
        if (nextCount <= 0) {
            return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        }
        return BigDecimal.valueOf(total / nextCount).setScale(2, RoundingMode.HALF_UP);
    }

    public static int clampRating(Integer rating) {
        if (rating == null) {
            return 5;
        }
        return Math.max(1, Math.min(5, rating));
    }
}
