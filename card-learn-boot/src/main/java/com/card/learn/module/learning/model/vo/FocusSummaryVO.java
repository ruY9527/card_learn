package com.card.learn.module.learning.model.vo;

import lombok.Data;

import java.io.Serializable;

/**
 * 专注番茄钟统计概览（v2.9）
 */
@Data
public class FocusSummaryVO implements Serializable {

    private static final long serialVersionUID = 1L;

    private int totalSessions;
    private int completedSessions;
    private int totalMinutes;
    private int todayMinutes;
    private int todayAwardedCount;
    private int awardedExpToday;
    private int dailyAwardLimit;
    private double avgMinutes;
}
