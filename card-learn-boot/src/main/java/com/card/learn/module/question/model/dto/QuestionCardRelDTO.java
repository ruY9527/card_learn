package com.card.learn.module.question.model.dto;

import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 题目与知识卡 M:N 语义关联 DTO（v7.2）
 */
@Data
public class QuestionCardRelDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long cardId;

    /** PRIMARY/SECONDARY/PREREQUISITE/DISTRACTOR */
    private String relationRole;

    /** 当为选项/干扰项关联时填写如 A/B/C/D */
    private String optionKey;

    /** 关联置信度或考查权重 0.00-1.00 */
    private BigDecimal weight;

    /** 考点映射说明 */
    private String relationNote;

    /** MANUAL/AI_MATCH/WRONG_TO_CARD/IMPORT */
    private String linkSource;

    /** APPROVED/PENDING/REJECTED */
    private String auditStatus;

    private Integer sortOrder;
}
