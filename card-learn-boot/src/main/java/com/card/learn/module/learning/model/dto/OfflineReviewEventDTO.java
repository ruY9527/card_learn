package com.card.learn.module.learning.model.dto;

import lombok.Data;

/**
 * 单条离线复习事件 DTO（v1.8）
 */
@Data
public class OfflineReviewEventDTO {

    /** 客户端生成的幂等事件 UUID */
    private String clientEventId;

    /** 卡片 ID */
    private Long cardId;

    /** SM-2 质量评分 (0-5) */
    private Integer quality;

    /** 可选掌握状态 (0不熟 1模糊 2掌握) */
    private Integer status;

    /** 可选学习耗时（秒） */
    private Integer studyDurationSec;

    /** 客户端离线复习时间（yyyy-MM-dd HH:mm:ss 或 ISO-8601） */
    private String reviewedAt;
}
