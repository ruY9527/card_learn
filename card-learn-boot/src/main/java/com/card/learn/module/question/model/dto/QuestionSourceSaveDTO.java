package com.card.learn.module.question.model.dto;

import lombok.Data;

import java.io.Serializable;

/**
 * 题目来源新增/编辑 DTO（v7.2）
 */
@Data
public class QuestionSourceSaveDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** UNIFIED_EXAM/SCHOOL_EXAM/TEXTBOOK/WORKBOOK/MOCK_PAPER/AI_VARIANT/USER_CUSTOM */
    private String sourceType;

    private String stageCode;

    private Long subjectId;

    private String sourceName;

    private Integer examYear;

    private String organization;

    private String editionOrRegion;

    /** 权威度 1-5 */
    private Integer authorityLevel;

    private String referenceUrl;

    private String description;

    /** PUBLIC/PRIVATE */
    private String visibility;

    /** 0正常 1停用 */
    private String status;
}
