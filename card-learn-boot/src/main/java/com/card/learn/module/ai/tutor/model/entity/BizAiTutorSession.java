package com.card.learn.module.ai.tutor.model.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * AI 多轮苏格拉底私教会话实体（v3.0）
 */
@Data
@TableName("biz_ai_tutor_session")
public class BizAiTutorSession implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(value = "session_id", type = IdType.AUTO)
    private Long sessionId;

    private Long userId;

    private Long cardId;

    private Long subjectId;

    private String title;

    private String mode;

    private Integer messageCount;

    private LocalDateTime lastActiveAt;

    private LocalDateTime createTime;
}
