package com.card.learn.module.learning.model.vo;

import lombok.Data;

import java.io.Serializable;

/**
 * 用户小时桶学习次数统计（画像聚合用）
 */
@Data
public class HourBucketVO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 用户ID */
    private Long userId;

    /** 小时 0-23 */
    private Integer hour;

    /** 学习次数 */
    private Long studyCount;
}
