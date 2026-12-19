package com.card.learn.module.learning.model.dto;

import lombok.Data;

/**
 * FSRS 算法偏好设置与迁移 DTO（v1.9）
 */
@Data
public class FsrsSettingsDTO {

    /** 调度算法：SM2 / FSRS */
    private String schedulerAlgorithm;

    /** 目标记忆保留率：0.80 - 0.95 */
    private Double desiredRetention;
}
