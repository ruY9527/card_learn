package com.card.learn.module.ai.discussion.model.vo;

import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 多 AI 圆桌单条发言消息视图
 */
@Data
public class DiscussionMessageVO implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long messageId;
    private Long discussionId;
    private Integer roundNo;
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
