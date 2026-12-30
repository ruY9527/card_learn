package com.card.learn.module.question.model.vo;

import com.card.learn.module.question.model.dto.QuestionOptionDTO;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 统一题库题目完整视图对象（v7.2）
 */
@Data
public class QuestionVO implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long questionId;

    private Long subjectId;

    private String subjectName;

    private Long chapterId;

    private String stageCode;

    private String questionType;

    private Long sourceId;

    private String sourceName;

    private String sourceType;

    private Integer sourceYear;

    private String sourceDetail;

    private String originalQuestionNo;

    private String sourceUrl;

    private String organization;

    private String editionOrRegion;

    private Integer authorityLevel;

    private Long materialId;

    private String materialTitle;

    private String materialType;

    private String materialContent;

    private Long parentQuestionId;

    private String variationType;

    private String stem;

    private List<QuestionOptionDTO> options;

    private String optionsJson;

    private String answer;

    private String analysis;

    private String scoringRubricJson;

    private Integer difficultyLevel;

    private Integer examFrequency;

    private Integer attemptCount;

    private Integer correctCount;

    private BigDecimal accuracyRate;

    private String scope;

    private String auditStatus;

    private String status;

    /** 关联的知识卡片列表（含语义角色与用户掌握态） */
    private List<QuestionCardLinkVO> cardLinks;

    /** 当前用户个人作答统计与收藏笔记 */
    private QuestionUserStatVO userStat;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime updateTime;
}
