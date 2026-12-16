package com.card.learn.module.learning.quiz;

import lombok.Data;

/**
 * 诊断报告聚合用的单题行（含卡片/科目/章节摘要）
 */
@Data
public class ReportRow {

    private Long cardId;
    private Long subjectId;
    private String subjectName;
    private Long chapterId;
    private String chapterName;
    private String frontContent;
    private Integer resultStatus;
    private Integer timeSpentSec;
}
