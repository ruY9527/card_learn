package com.card.learn.module.ai.discussion.model.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * v7.0 多 AI 自主协同对话消息明细实体
 */
@Data
@TableName("biz_ai_discussion_message")
public class BizAiDiscussionMessage implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(value = "message_id", type = IdType.AUTO)
    private Long messageId;

    private Long discussionId;

    private Integer roundNo;

    /** USER / AGENT / SUMMARY */
    private String speakerType;

    private String speakerName;

    private String speakerRole;

    private Long profileId;

    private String modelName;

    private String content;

    private Integer tokenUsed;

    private Integer latencyMs;

    private LocalDateTime createTime;
}
