package com.card.learn.module.ai.discussion.model.vo;

import lombok.Data;

import java.io.Serializable;

/**
 * 单次推进 AI 发言的返回结果
 */
@Data
public class DiscussionTurnResultVO implements Serializable {

    private static final long serialVersionUID = 1L;

    private DiscussionSessionVO session;
    private DiscussionMessageVO message;
    private Boolean fallbackUsed;
    private Boolean finished;
    private String finishReason;
    private Integer remainingToday;
}
