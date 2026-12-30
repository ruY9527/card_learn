package com.card.learn.module.learning.model.vo;

import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 专注番茄钟统计概览（v2.9 / v6.10 扩展趋势、科目分布与近期记录）
 */
@Data
public class FocusSummaryVO implements Serializable {

    private static final long serialVersionUID = 1L;

    private int totalSessions;
    private int completedSessions;
    private int abortedSessions;
    private int totalMinutes;
    private int todayMinutes;
    private int todayAwardedCount;
    private int awardedExpToday;
    private int dailyAwardLimit;
    private double avgMinutes;
    private int totalCompletedCards;
    private int longestSessionMinutes;
    private int currentStreakDays;
    private int completionRatePercent;
    private List<DailyPoint> dailyTrend;
    private List<SubjectStat> subjectStats;
    private List<SessionItem> recentSessions;

    @Data
    public static class DailyPoint implements Serializable {
        private static final long serialVersionUID = 1L;
        private String date;
        private String label;
        private int minutes;
        private int sessions;
        private int completedCards;
    }

    @Data
    public static class SubjectStat implements Serializable {
        private static final long serialVersionUID = 1L;
        private Long subjectId;
        private int minutes;
        private int sessions;
        private int completedCards;
    }

    @Data
    public static class SessionItem implements Serializable {
        private static final long serialVersionUID = 1L;
        private Long sessionId;
        private Long subjectId;
        private Long groupId;
        private String mode;
        private Integer plannedMinutes;
        private Integer actualMinutes;
        private Integer completedCards;
        private String status;
        private LocalDateTime startedAt;
        private LocalDateTime finishedAt;
    }
}
