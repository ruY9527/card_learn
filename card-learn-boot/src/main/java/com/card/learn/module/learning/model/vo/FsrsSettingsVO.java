package com.card.learn.module.learning.model.vo;

import lombok.Data;

/**
 * 用户记忆算法偏好设置 VO（v1.9）
 */
@Data
public class FsrsSettingsVO {

    private String schedulerAlgorithm;

    private Double desiredRetention;

    private Long migratedCardCount;

    private Long totalProgressCount;
}
