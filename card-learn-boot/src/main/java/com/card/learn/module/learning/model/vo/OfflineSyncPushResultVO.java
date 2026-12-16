package com.card.learn.module.learning.model.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * 离线复习上行同步结果 VO（v1.8）
 */
@Data
public class OfflineSyncPushResultVO {

    private Integer accepted = 0;

    private Integer duplicateSkipped = 0;

    private Integer failedCount = 0;

    private List<String> failedEventIds = new ArrayList<String>();

    private List<OfflineSyncPackVO.OfflineProgressItem> latestProgressList =
            new ArrayList<OfflineSyncPackVO.OfflineProgressItem>();

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime serverSyncTime;
}
