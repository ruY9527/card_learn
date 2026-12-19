package com.card.learn.module.learning.model.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * 自适应备考路线图详情 VO（v1.9）
 */
@Data
public class RoadmapDetailVO {

    private Long roadmapId;

    private String title;

    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate targetExamDate;

    private Long daysToExam;

    private List<Long> subjectIds = new ArrayList<Long>();

    private Integer dailyNewCards;

    private Integer dailyMinutes;

    private Integer sprintReserveDays;

    private Integer totalTargetCards;

    private Integer totalCompletedCards;

    private Double completionRatePercent;

    private Boolean overloaded;

    private Integer suggestedDailyNewCards;

    /** 总体推进状态: ON_TRACK / BEHIND / COMPLETED */
    private String paceStatus;

    private Integer behindCards;

    private String status;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime lastReplannedAt;

    private List<MilestoneVO> milestones = new ArrayList<MilestoneVO>();

    @Data
    public static class MilestoneVO {
        private Long milestoneId;
        private Integer weekIndex;
        @JsonFormat(pattern = "yyyy-MM-dd")
        private LocalDate startDate;
        @JsonFormat(pattern = "yyyy-MM-dd")
        private LocalDate endDate;
        private Long subjectId;
        private String subjectName;
        private Long chapterId;
        private String chapterName;
        private Integer targetCards;
        private Integer completedCards;
        private String status;
    }
}
