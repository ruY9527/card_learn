package com.card.learn.module.learning.model.vo;

import lombok.Data;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

/**
 * 每日备考晨报 VO（v3.3）
 * <p>
 * 聚合距考试天数、今日到期复习数、今日路线图待新学卡数、考前高危 Top-3、
 * 近 7 天错题数、连续打卡天数与一条行动建议文案，供首页「一键开刷」行动卡消费。
 */
@Data
public class DailyBriefingVO implements Serializable {
    private static final long serialVersionUID = 1L;

    /** 晨报日期 yyyy-MM-dd */
    private String date;

    /** 是否存在活跃备考路线图 */
    private boolean hasActiveRoadmap;

    /** 活跃路线图标题（无活跃路线图时为空） */
    private String roadmapTitle;

    /** 距活跃路线图考试天数（无活跃路线图时为 0） */
    private Long daysToExam;

    /** 今日到期复习数 */
    private int todayDueReviewCount;

    /** 今日路线图待新学卡数 */
    private int todayNewCardCount;

    /** 近 7 天错题数 */
    private int recentWrongCount;

    /** 连续打卡天数（断签归零） */
    private int currentStreak;

    /** 行动建议文案 */
    private String advice;

    /** 考前高危 Top-3 卡片 */
    private List<HighRiskCardVO> highRiskCards = new ArrayList<HighRiskCardVO>();

    @Data
    public static class HighRiskCardVO implements Serializable {
        private static final long serialVersionUID = 1L;
        private Long cardId;
        private Long subjectId;
        private String frontContent;
        private int riskScore;
        private String riskLevel;
        private int failStreak;
    }
}
