package com.card.learn.module.learning.model.vo;

import lombok.Data;

import java.util.ArrayList;
import java.util.List;

/**
 * 今日备考统一执行清单 VO（今日新学 + 今日高优复习，v1.9）
 */
@Data
public class RoadmapTodayVO {

    private Boolean hasActiveRoadmap;

    private Long roadmapId;

    private String roadmapTitle;

    private Long daysToExam;

    private Integer currentWeekIndex;

    private Integer dailyNewTarget;

    private Integer todayDueReviewCount;

    private String paceStatus;

    private List<TodayNewCardItem> newCards = new ArrayList<TodayNewCardItem>();

    @Data
    public static class TodayNewCardItem {
        private Long cardId;
        private Long subjectId;
        private String subjectName;
        private Long chapterId;
        private String chapterName;
        private String frontContent;
        private String cardType;
    }
}
