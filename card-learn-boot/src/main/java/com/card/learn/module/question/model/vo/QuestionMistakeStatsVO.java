package com.card.learn.module.question.model.vo;

import lombok.Data;

import java.io.Serializable;
import java.util.List;

/**
 * 学习端错题归因与科目分布统计 VO（v7.3）
 */
@Data
public class QuestionMistakeStatsVO implements Serializable {

    private static final long serialVersionUID = 1L;

    private Integer totalWrong;

    private List<MistakeBucketVO> byReason;

    private List<MistakeBucketVO> bySubject;

    @Data
    public static class MistakeBucketVO implements Serializable {

        private static final long serialVersionUID = 1L;

        private String key;

        private String label;

        private Integer count;
    }
}
