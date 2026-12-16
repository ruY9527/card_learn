package com.card.learn.module.content.model.vo;

import lombok.Data;

import java.util.Map;

/**
 * 题库健康度巡检报告 VO（v1.7）
 */
@Data
public class CardQualityReportVO {

    private Long subjectId;

    private Integer totalCards;

    private Integer healthyCards;

    private Integer healthScore;

    private Map<String, Integer> issueCounts;
}
