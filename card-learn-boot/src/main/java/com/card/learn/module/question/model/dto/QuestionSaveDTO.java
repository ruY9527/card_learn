package com.card.learn.module.question.model.dto;

import lombok.Data;

import java.io.Serializable;
import java.util.List;

/**
 * 统一题库题目新增/编辑 DTO（支持同步保存题卡 M:N 关联，v7.2）
 */
@Data
public class QuestionSaveDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long subjectId;

    private Long chapterId;

    private String stageCode;

    /** SINGLE/MULTIPLE/JUDGE/FILL_BLANK/ESSAY/CODE/CASE_SUB */
    private String questionType;

    private Long sourceId;

    private Integer sourceYear;

    private String sourceDetail;

    private String originalQuestionNo;

    private String sourceUrl;

    private Long materialId;

    private Long parentQuestionId;

    /** ORIGINAL/NUMERICAL_CHANGE/CONDITION_TWIST/REVERSE_ASK */
    private String variationType;

    private String stem;

    /** 结构化选项列表（优先使用，自动序列化为 optionsJson） */
    private List<QuestionOptionDTO> options;

    /** 原始 JSON 选项字符串（兼容旧客户端） */
    private String optionsJson;

    private String answer;

    private String analysis;

    private String scoringRubricJson;

    private Integer difficultyLevel;

    private Integer examFrequency;

    /** OFFICIAL/PUBLIC/PRIVATE */
    private String scope;

    /** APPROVED/PENDING/REJECTED */
    private String auditStatus;

    /** 0正常 1停用 */
    private String status;

    /** 若非 null，则以本列表原子覆盖该题目的题卡关联 */
    private List<QuestionCardRelDTO> cardLinks;
}
