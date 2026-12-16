package com.card.learn.module.learning.model.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 历史快测记录（分数趋势）
 */
@Data
public class QuizHistoryVO implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long sessionId;
    private String mode;
    private Long subjectId;
    private Long chapterId;
    private Long deckId;
    private Integer totalCount;
    private Integer answeredCount;
    private Integer correctCount;
    private Integer score;
    private String status;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime startTime;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime finishTime;
}
