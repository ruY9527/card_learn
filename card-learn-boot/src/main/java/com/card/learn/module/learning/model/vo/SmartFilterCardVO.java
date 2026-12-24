package com.card.learn.module.learning.model.vo;

import lombok.Data;

import java.io.Serializable;

/**
 * 多维动态筛卡结果卡片 VO（v3.3）
 */
@Data
public class SmartFilterCardVO implements Serializable {
    private static final long serialVersionUID = 1L;

    private Long cardId;
    private Long subjectId;
    private Long chapterId;
    private String cardType;
    private String frontContent;
    private String backContent;
    private Integer difficultyLevel;
    /** 掌握状态 0未学 1模糊 2掌握 */
    private Integer status;
    /** 连续不熟/失败次数 */
    private Integer failStreak;
    /** 挖空数量（CLOZE 卡片） */
    private Integer clozeCount;
}
