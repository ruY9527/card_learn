package com.card.learn.module.learning.model.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 错题本卡片（动态归集，无冗余存储）
 */
@Data
public class WrongCardVO implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long cardId;
    private Long subjectId;
    private String subjectName;
    private Long chapterId;
    private String frontContent;
    private String backContent;
    private String cardType;
    private Integer clozeCount;
    private Integer status;
    private Integer failStreak;
    private Integer lastQuality;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime lastStudyTime;
}
