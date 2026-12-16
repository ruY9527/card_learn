package com.card.learn.module.learning.model.entity;

import com.baomidou.mybatisplus.annotation.*;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 考前冲刺模拟快测会话（v1.6）
 */
@Data
@TableName("biz_quiz_session")
public class BizQuizSession implements Serializable {

    private static final long serialVersionUID = 1L;

    public static final String STATUS_IN_PROGRESS = "IN_PROGRESS";
    public static final String STATUS_COMPLETED = "COMPLETED";
    public static final String STATUS_ABANDONED = "ABANDONED";

    @TableId(value = "session_id", type = IdType.AUTO)
    private Long sessionId;

    private Long userId;

    /** WEAK_FIRST / CHAPTER / DECK / RANDOM */
    private String mode;

    private Long subjectId;

    private Long chapterId;

    private Long deckId;

    private Integer totalCount;

    private Integer answeredCount;

    private Integer correctCount;

    private Integer fuzzyCount;

    private Integer wrongCount;

    private Integer score;

    private Integer timeLimitSec;

    private Integer timeSpentSec;

    private String status;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime startTime;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime finishTime;
}
