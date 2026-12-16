package com.card.learn.module.learning.model.dto;

import lombok.Data;

import java.util.List;

/**
 * 批量上行离线复习记录 DTO（v1.8）
 */
@Data
public class OfflineSyncPushDTO {

    private String deviceId;

    private List<OfflineReviewEventDTO> events;
}
