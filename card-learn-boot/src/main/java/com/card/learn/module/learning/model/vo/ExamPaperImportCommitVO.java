package com.card.learn.module.learning.model.vo;

import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 真题试卷批量导入确认落库结果（v3.1）
 */
@Data
public class ExamPaperImportCommitVO implements Serializable {
    private static final long serialVersionUID = 1L;

    private Long paperId;
    private String title;
    private int questionCount;
    private BigDecimal totalScore;
    private String status;
}
