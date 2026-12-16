package com.card.learn.module.learning.model.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * 离线卡片同步包 VO（v1.8）
 */
@Data
public class OfflineSyncPackVO {

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime serverSyncTime;

    private Boolean fullSync;

    private List<OfflineChapterItem> chapters = new ArrayList<OfflineChapterItem>();

    private List<OfflineCardItem> cards = new ArrayList<OfflineCardItem>();

    private List<OfflineProgressItem> progressList = new ArrayList<OfflineProgressItem>();

    private List<Long> deletedCardIds = new ArrayList<Long>();

    @Data
    public static class OfflineChapterItem {
        private Long chapterId;
        private Long subjectId;
        private Long parentId;
        private String chapterName;
        private Integer orderNum;
    }

    @Data
    public static class OfflineCardItem {
        private Long cardId;
        private Long subjectId;
        private Long chapterId;
        private String cardType;
        private String frontContent;
        private String backContent;
        private Integer difficultyLevel;
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
        private LocalDateTime updateTime;
    }

    @Data
    public static class OfflineProgressItem {
        private Long cardId;
        private Integer status;
        private Double easeFactor;
        private Integer repetitions;
        private Integer intervalDays;
        private Integer failStreak;
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
        private LocalDateTime nextReviewTime;
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
        private LocalDateTime updateTime;
    }
}
