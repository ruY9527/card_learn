package com.card.learn.module.learning.model.vo;

import lombok.Data;

import java.io.Serializable;
import java.util.List;

/**
 * 今日智能复习队列 VO
 */
@Data
public class SmartReviewQueueVO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 今日总到期卡片数 */
    private Integer totalDueCount;

    /** 用户每日复习上限 */
    private Integer dailyCap;

    /** 超载积压数 = max(0, totalDueCount - dailyCap) */
    private Integer overloadCount;

    /** 推荐今日优先复习的 Top dailyCap 张卡片 */
    private List<SmartReviewCardVO> recommendedCards;
}
