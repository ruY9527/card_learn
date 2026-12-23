package com.card.learn.module.ai.tutor.model.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * AI 多轮私教消息明细实体（v3.0）
 */
@Data
@TableName("biz_ai_tutor_message")
public class BizAiTutorMessage implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(value = "message_id", type = IdType.AUTO)
    private Long messageId;

    private Long sessionId;

    private String role;

    private String content;

    private String ragSourcesJson;

    private String modelName;

    private Integer tokenUsed;

    private LocalDateTime createTime;
}
