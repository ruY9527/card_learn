package com.card.learn.module.learning.model.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 多考期路线图列表项（v3.2）
 */
@Data
public class RoadmapListItemVO implements Serializable {
    private static final long serialVersionUID = 1L;

    private Long roadmapId;
    private String title;
    private LocalDate targetExamDate;
    private Long daysToExam;
    private String status;
    private Integer dailyNewCards;
    private Integer sprintReserveDays;
    private Integer totalTargetCards;
    private Integer totalCompletedCards;
    private Double completionRatePercent;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;
}
