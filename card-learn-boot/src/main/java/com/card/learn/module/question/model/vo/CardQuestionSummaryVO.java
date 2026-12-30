package com.card.learn.module.question.model.vo;

import lombok.Data;

import java.io.Serializable;
import java.util.List;

/**
 * 单张知识卡片的关联题目聚合与考频摘要 VO（v7.2）
 */
@Data
public class CardQuestionSummaryVO implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long cardId;

    private Integer totalCount;

    /** 真题数量（UNIFIED_EXAM + SCHOOL_EXAM） */
    private Integer realExamCount;

    /** 涉及的真题年份列表（倒序去重） */
    private List<Integer> examYears;

    /** 当前用户已做题数 */
    private Integer attemptedCount;

    /** 当前用户最近做错题数 */
    private Integer wrongCount;

    /** 关联题目列表（按核心主考优先、真题优先排序） */
    private List<QuestionVO> questions;
}
