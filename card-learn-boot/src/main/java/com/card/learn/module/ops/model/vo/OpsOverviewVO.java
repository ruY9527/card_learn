package com.card.learn.module.ops.model.vo;

import lombok.Data;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

/**
 * v3.0 管理后台运营可观测总览视图
 */
@Data
public class OpsOverviewVO implements Serializable {

    private static final long serialVersionUID = 1L;

    private ActiveBlock active;

    private AlgorithmBlock algorithm;

    private AiBlock ai;

    private BacklogBlock backlog;

    private String generatedAt;

    @Data
    public static class ActiveBlock implements Serializable {
        private static final long serialVersionUID = 1L;
        /** 今日活跃用户数 */
        private int dau;
        /** 今日刷卡学习次数 */
        private int todaySwipeCount;
        /** 今日完成番茄钟数 */
        private int todayFocusCount;
    }

    @Data
    public static class AlgorithmBlock implements Serializable {
        private static final long serialVersionUID = 1L;
        private int sm2Users;
        private int fsrsUsers;
        /** SM-2 用户占比（0-100） */
        private double sm2Percent;
        /** FSRS 用户占比（0-100） */
        private double fsrsPercent;
        /** 已完成个性化校准的用户数 */
        private int calibratedUsers;
    }

    @Data
    public static class AiBlock implements Serializable {
        private static final long serialVersionUID = 1L;
        /** 近 7 天 AI 调用次数 */
        private int last7DaysCalls;
        /** 近 7 天 Token 消耗 */
        private long last7DaysTokens;
        /** 近 7 天失败/降级次数 */
        private int last7DaysFailedOrDegraded;
        /** 失败/降级占比（0-100） */
        private double failureDegradeRatePercent;
        private List<DailyAiUsage> dailyUsage = new ArrayList<DailyAiUsage>();
    }

    @Data
    public static class DailyAiUsage implements Serializable {
        private static final long serialVersionUID = 1L;
        private String date;
        private int callCount;
        private int failedCount;
        private long totalTokens;
    }

    @Data
    public static class BacklogBlock implements Serializable {
        private static final long serialVersionUID = 1L;
        private int pendingCardDrafts;
        private int pendingGraphEdges;
        private int pendingFeedback;
        private int totalPending;
    }
}
