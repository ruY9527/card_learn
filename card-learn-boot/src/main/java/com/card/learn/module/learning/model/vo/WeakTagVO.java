package com.card.learn.module.learning.model.vo;

import lombok.Data;

import java.io.Serializable;

/**
 * 标签级掌握度与薄弱标签诊断 VO（v3.4）
 */
@Data
public class WeakTagVO implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long tagId;
    private String tagName;
    private Long subjectId;

    /** 标签关联的有效卡片总数 */
    private Integer totalCards;

    /** 已学习卡片数（status >= 1） */
    private Integer learnedCards;

    /** 已掌握卡片数（status == 2） */
    private Integer masteredCards;

    /** 薄弱卡片数（status=0 或 failStreak>=2，无进度按未学计入） */
    private Integer weakCards;

    /** 掌握率百分比（0-100，保留 1 位小数） */
    private Double masteryRatePercent;

    /** 平均记忆保留率百分比（0-100，保留 1 位小数） */
    private Double avgRetrievabilityPercent;
}
