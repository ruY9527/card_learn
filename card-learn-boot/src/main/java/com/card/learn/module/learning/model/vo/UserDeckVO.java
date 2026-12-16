package com.card.learn.module.learning.model.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 用户卡组摘要
 */
@Data
public class UserDeckVO implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long deckId;
    private Long userId;
    private String deckName;
    private String description;
    private String coverTheme;
    private Integer isPublic;
    private String shareCode;
    private Integer cloneCount;
    private Integer cardCount;
    private Integer masteredCount;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;
}
