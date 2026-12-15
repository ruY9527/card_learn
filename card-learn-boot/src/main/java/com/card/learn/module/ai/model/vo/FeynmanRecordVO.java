package com.card.learn.module.ai.model.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 费曼自测批改记录 VO
 */
@Data
public class FeynmanRecordVO implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long id;

    private Long cardId;

    private String userAnswer;

    /** 综合评分(0-100) */
    private Integer score;

    /** 准确性评分(0-100) */
    private Integer accuracyScore;

    /** 完整性评分(0-100) */
    private Integer completenessScore;

    /** 批改反馈（Markdown） */
    private String feedbackMarkdown;

    /** 建议掌握状态(0不熟 1模糊 2掌握) */
    private Integer suggestedStatus;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;
}
