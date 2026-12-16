package com.card.learn.module.learning.model.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * 交卷诊断报告
 */
@Data
public class QuizReportVO implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long sessionId;
    private String mode;
    private int totalCount;
    private int answeredCount;
    private int correctCount;
    private int fuzzyCount;
    private int wrongCount;

    /** 综合得分 = round((correct + fuzzy*0.5)/total*100) */
    private int score;

    private Integer timeLimitSec;
    private int timeSpentSec;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime startTime;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime finishTime;

    private List<ChapterAccuracyVO> chapterAccuracy = new ArrayList<ChapterAccuracyVO>();
    private List<SubjectAccuracyVO> subjectAccuracy = new ArrayList<SubjectAccuracyVO>();
    private List<QuizSlowCardVO> slowestCards = new ArrayList<QuizSlowCardVO>();
    private List<Long> wrongCardIds = new ArrayList<Long>();
}
