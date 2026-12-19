package com.card.learn.module.learning.model.vo;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.ArrayList;
import java.util.List;

/**
 * 单卡 FSRS 四档评分间隔预览 VO（v1.9）
 */
@Data
public class FsrsCardPreviewVO {

    private Long cardId;

    private String schedulerAlgorithm;

    private Double desiredRetention;

    /** 当前实时可提取性百分比 0-100 */
    private Double currentRetrievabilityPercent;

    private Double currentStability;

    private Double currentDifficulty;

    private String currentState;

    private List<GradeOption> options = new ArrayList<GradeOption>();

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class GradeOption {
        /** 1=Again, 2=Hard, 3=Good, 4=Easy */
        private Integer grade;
        private String label;
        private Integer intervalDays;
        private Double nextStability;
        private Double nextDifficulty;
    }
}
