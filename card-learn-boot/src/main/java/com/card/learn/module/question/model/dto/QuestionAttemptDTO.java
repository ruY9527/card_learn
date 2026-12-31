package com.card.learn.module.question.model.dto;

import lombok.Data;

import java.io.Serializable;

/**
 * 独立单题作答提交 DTO（v7.2）
 */
@Data
public class QuestionAttemptDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 若从某张知识卡抽屉进入练题，记录来源卡片 ID */
    private Long sourceCardId;

    /** CARD_PRACTICE/BANK_DRILL/WRONG_RETRY/EXAM_PAPER */
    private String practiceScene;

    /** 用户作答内容（单选 A / 多选 A,C / 判断 正确 / 简答文本） */
    private String userAnswer;

    /** 主观题自评（仅当主观题由用户自评对错时传入：1掌握/正确 0未掌握/错误） */
    private Integer selfEvalCorrect;

    /** 本题耗时（秒） */
    private Integer spentSeconds;

    /** 错因标签：CONCEPT_BLUR / CARELESS / CALC_ERROR / TRAP_OPTION / FORGOT */
    private String mistakeReasonTag;

    /** 答错时是否自动将已掌握的关联知识卡降级为待巩固（v7.4 闭环） */
    private Boolean autoDemoteOnWrong;
}
