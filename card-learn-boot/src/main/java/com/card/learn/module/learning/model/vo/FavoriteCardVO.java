package com.card.learn.module.learning.model.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 收藏夹卡片摘要
 */
@Data
public class FavoriteCardVO implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long cardId;
    private Long subjectId;
    private String subjectName;
    private Long chapterId;
    private String cardType;
    private Integer clozeCount;
    private String frontContent;
    private String backContent;
    private Integer status;
    private String remark;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime favoriteTime;
}
