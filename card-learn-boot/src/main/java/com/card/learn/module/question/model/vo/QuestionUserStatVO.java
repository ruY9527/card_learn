package com.card.learn.module.question.model.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 当前用户单题作答统计视图（v7.2）
 */
@Data
public class QuestionUserStatVO implements Serializable {

    private static final long serialVersionUID = 1L;

    private Integer attemptCount;

    private Integer correctCount;

    private Integer wrongCount;

    private Integer lastIsCorrect;

    private String lastUserAnswer;

    private String lastMistakeReason;

    private Integer favorited;

    private String personalNote;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime lastAttemptAt;
}
