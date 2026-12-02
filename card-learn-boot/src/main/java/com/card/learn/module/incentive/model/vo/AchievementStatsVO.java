package com.card.learn.module.incentive.model.vo;

import lombok.Data;

import java.io.Serializable;

/**
 * 成就统计概览VO
 */
@Data
public class AchievementStatsVO implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 成就总数
     */
    private Long totalAchievements;

    public AchievementStatsVO() {}

    public AchievementStatsVO(Long totalAchievements) {
        this.totalAchievements = totalAchievements;
    }
}
