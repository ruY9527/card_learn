package com.card.learn.module.learning.model.dto;

import lombok.Data;

import java.io.Serializable;

/**
 * 开始专注会话请求（v2.9）
 */
@Data
public class FocusStartDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long subjectId;
    private Long chapterId;
    private Long groupId;
    /** POMODORO / CUSTOM */
    private String mode;
    /** 计划专注分钟数，默认 25 */
    private Integer plannedMinutes;
}
