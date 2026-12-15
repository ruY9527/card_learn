package com.card.learn.module.ai.model.vo;

import lombok.Data;

import java.io.Serializable;

/**
 * 当前用户今日 AI 配额与功能开关状态
 */
@Data
public class AiQuotaVO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** AI 功能是否开启 */
    private Boolean enabled;

    /** 每日配额上限 */
    private Integer dailyQuota;

    /** 今日已用 */
    private Integer usedToday;

    /** 今日剩余 */
    private Integer remainingToday;
}
