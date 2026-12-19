package com.card.learn.module.learning.model.vo;

import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * 模考交卷诊断报告 VO（v2.0）
 */
@Data
public class ExamReportVO implements Serializable {
    private static final long serialVersionUID = 1L;

    private Long attemptId;
    private Long paperId;
    private String title;
    private BigDecimal obtainedScore;
    private BigDecimal totalScore;
    private int correctCount;
    private int wrongCount;
    private int pendingEssayCount;
    private int spentSeconds;
    private LocalDateTime submittedAt;
    private List<TypeAccuracyItem> typeAccuracies = new ArrayList<TypeAccuracyItem>();
    private List<SubjectAccuracyItem> subjectAccuracies = new ArrayList<SubjectAccuracyItem>();
    private List<ExamQuestionVO> questions = new ArrayList<ExamQuestionVO>();

    @Data
    public static class TypeAccuracyItem implements Serializable {
        private static final long serialVersionUID = 1L;
        private String questionType;
        private int total;
        private int correct;
        private double accuracyPercent;
    }

    @Data
    public static class SubjectAccuracyItem implements Serializable {
        private static final long serialVersionUID = 1L;
        private Long subjectId;
        private int total;
        private int correct;
        private double accuracyPercent;
    }
}
