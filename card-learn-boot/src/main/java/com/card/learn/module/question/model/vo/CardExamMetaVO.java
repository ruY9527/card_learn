package com.card.learn.module.question.model.vo;

import lombok.Data;

import java.io.Serializable;
import java.util.List;

/**
 * 知识卡片正面真题考频热力摘要（批量查询供刷卡页角标展示，v7.3）
 */
@Data
public class CardExamMetaVO implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long cardId;

    private Integer totalCount;

    private Integer realExamCount;

    private Integer latestExamYear;

    private List<Integer> examYears;
}
