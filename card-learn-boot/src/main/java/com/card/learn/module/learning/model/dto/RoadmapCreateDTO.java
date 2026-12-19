package com.card.learn.module.learning.model.dto;

import lombok.Data;

import java.util.List;

/**
 * 创建自适应备考路线图 DTO（v1.9）
 */
@Data
public class RoadmapCreateDTO {

    private String title;

    /** 目标考试日期 yyyy-MM-dd */
    private String targetExamDate;

    /** 包含的科目 ID 列表 */
    private List<Long> subjectIds;

    /** 每日新学卡片配额 (5-100) */
    private Integer dailyNewCards = 20;

    /** 每日预计投入分钟数 */
    private Integer dailyMinutes = 45;

    /** 考前冲刺留白天数 (0-60) */
    private Integer sprintReserveDays = 14;
}
