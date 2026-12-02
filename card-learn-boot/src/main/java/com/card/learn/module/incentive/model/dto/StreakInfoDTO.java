package com.card.learn.module.incentive.model.dto;

import lombok.Data;

import java.io.Serializable;
import java.time.LocalDate;

/**
 * 连续学习记录视图（跨模块传输用）
 */
@Data
public class StreakInfoDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 当前连续天数 */
    private Integer currentStreak;

    /** 最长连续天数 */
    private Integer longestStreak;

    /** 最后学习日期 */
    private LocalDate lastStudyDate;

    /** 累计学习天数 */
    private Integer totalDays;
}
