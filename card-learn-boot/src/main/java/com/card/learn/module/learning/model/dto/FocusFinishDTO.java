package com.card.learn.module.learning.model.dto;

import lombok.Data;

import java.io.Serializable;

/**
 * 结束专注会话请求（v2.9）
 */
@Data
public class FocusFinishDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 实际专注分钟数（须 >= 10 分钟才发奖） */
    private Integer actualMinutes;
    /** 本轮完成卡片数 */
    private Integer completedCards;
    /** 是否中途放弃 */
    private Boolean aborted;
}
