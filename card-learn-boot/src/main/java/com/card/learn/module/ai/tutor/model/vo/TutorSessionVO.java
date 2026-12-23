package com.card.learn.module.ai.tutor.model.vo;

import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 私教会话视图（v3.0）
 */
@Data
public class TutorSessionVO implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long sessionId;

    private Long cardId;

    private Long subjectId;

    private String title;

    private String mode;

    private Integer messageCount;

    private LocalDateTime lastActiveAt;

    private LocalDateTime createTime;
}
