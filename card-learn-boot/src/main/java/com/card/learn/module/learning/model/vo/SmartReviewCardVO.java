package com.card.learn.module.learning.model.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 智能复习队列卡片 VO（SQL 行 + 优先级计算结果合并）
 */
@Data
public class SmartReviewCardVO implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long cardId;

    private Long subjectId;

    private String frontContent;

    private String backContent;

    private Integer difficultyLevel;

    /** 掌握状态 0未学 1模糊 2掌握 */
    private Integer status;

    /** SM-2 间隔天数 */
    private Integer intervalDays;

    /** 上次复习间隔天数 */
    private Integer lastReviewInterval;

    /** 连续重来/不熟次数 */
    private Integer failStreak;

    /** 上次 SM-2 质量评分 */
    private Integer lastQuality;

    private Double easeFactor;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime nextReviewTime;

    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate predictedForgetDate;

    /** 是否为激活的薄弱点：1 是 / 0 否 */
    private Integer activeWeakPoint;

    /** 四维综合优先级 0-100 */
    private Double priorityScore;

    private Double overdueScore;

    private Double weakScore;

    private Double difficultyScore;

    private Double sprintScore;

    /** 已超期天数 */
    private Long overdueDays;

    /** 风险等级 HIGH / MEDIUM / LOW */
    private String riskLevel;
}
