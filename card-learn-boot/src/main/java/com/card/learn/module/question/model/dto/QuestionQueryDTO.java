package com.card.learn.module.question.model.dto;

import lombok.Data;

import java.io.Serializable;

/**
 * 题目多维检索 DTO（管理端 & 学习端共用，v7.2）
 */
@Data
public class QuestionQueryDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long subjectId;

    private Long chapterId;

    private Long sourceId;

    /** UNIFIED_EXAM/SCHOOL_EXAM/TEXTBOOK/WORKBOOK/MOCK_PAPER/AI_VARIANT/USER_CUSTOM */
    private String sourceType;

    private Integer sourceYear;

    /** SINGLE/MULTIPLE/JUDGE/FILL_BLANK/ESSAY/CODE/CASE_SUB */
    private String questionType;

    private Integer difficultyLevel;

    private Long cardId;

    private String keyword;

    /** 仅看未关联任何知识卡的题目（管理端巡检） */
    private Boolean onlyUnlinked;

    /** 学习端过滤：ALL / UNATTEMPTED / WRONG / FAVORITED */
    private String userFilter;

    /** 学习端按错因标签过滤：CONCEPT_BLUR / TRAP_OPTION / CALC_ERROR / FORGOT / CARELESS / UNCLASSIFIED */
    private String mistakeReason;

    /** 按母题 ID 筛选变式家族 */
    private Long parentQuestionId;

    /** 按共享材料 ID 筛选子题 */
    private Long materialId;

    /** 状态过滤：0正常 1停用（学习端强制为 0） */
    private String status;

    private Integer pageNum = 1;

    private Integer pageSize = 15;
}
