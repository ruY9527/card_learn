package com.card.learn.module.content.model.vo;

import lombok.Data;

import java.util.List;

/**
 * 题库健康度单条问题卡片 VO（v1.7）
 */
@Data
public class CardQualityIssueVO {

    private Long cardId;

    private Long subjectId;

    private String subjectName;

    private String frontContent;

    private String cardType;

    private String issueType;

    private String issueDetail;

    private List<Long> duplicateCardIds;
}
