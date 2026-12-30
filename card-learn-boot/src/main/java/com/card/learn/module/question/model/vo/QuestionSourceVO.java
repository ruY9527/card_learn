package com.card.learn.module.question.model.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 题目来源视图对象（v7.2）
 */
@Data
public class QuestionSourceVO implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long sourceId;

    private String sourceType;

    private String stageCode;

    private Long subjectId;

    private String subjectName;

    private String sourceName;

    private Integer examYear;

    private String organization;

    private String editionOrRegion;

    private Integer authorityLevel;

    private String referenceUrl;

    private String description;

    private String visibility;

    private String status;

    /** 已收录题目数量 */
    private Integer questionCount;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime updateTime;
}
