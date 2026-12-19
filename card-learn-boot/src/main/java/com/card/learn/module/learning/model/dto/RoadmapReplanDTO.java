package com.card.learn.module.learning.model.dto;

import lombok.Data;

/**
 * 一键动态重排备考路线图 DTO（v1.9）
 */
@Data
public class RoadmapReplanDTO {

    private String targetExamDate;

    private Integer dailyNewCards;

    private Integer sprintReserveDays;
}
