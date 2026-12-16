package com.card.learn.module.learning.model.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * 离线同步状态与可离线科目概览 VO（v1.8）
 */
@Data
public class OfflineSyncStatusVO {

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime lastSyncedAt;

    private Long totalSyncedCount = 0L;

    private List<OfflineSubjectMeta> subjects = new ArrayList<OfflineSubjectMeta>();

    @Data
    public static class OfflineSubjectMeta {
        private Long subjectId;
        private String subjectName;
        private Long cardCount;
    }
}
