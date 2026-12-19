package com.card.learn.module.learning.model.vo;

import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 共享卡组广场项 VO（v2.1）
 */
@Data
public class PlazaDeckVO implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long deckId;
    private Long ownerId;
    private Long subjectId;
    private String deckName;
    private String description;
    private String coverTheme;
    private String shareCode;
    private Integer cloneCount;
    private Integer subscriberCount;
    private BigDecimal ratingAvg;
    private Integer ratingCount;
    private Integer contentVersion;
    private double hotScore;
    private boolean subscribed;
    private Integer syncedVersion;
    private Integer myRating;
    private boolean hasUpdate;
    private LocalDateTime updateTime;
}
