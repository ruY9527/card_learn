package com.card.learn.module.learning.model.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 沉浸式专注番茄钟会话实体（v2.9）
 */
@Data
@TableName("biz_focus_session")
public class BizFocusSession implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(value = "session_id", type = IdType.AUTO)
    private Long sessionId;

    private Long userId;

    private Long subjectId;

    private Long chapterId;

    private Long groupId;

    private String mode;

    private Integer plannedMinutes;

    private Integer actualMinutes;

    private Integer completedCards;

    private String status;

    private LocalDateTime startedAt;

    private LocalDateTime finishedAt;
}
