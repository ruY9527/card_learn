package com.card.learn.module.ai.discussion.model.vo;

import lombok.Data;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

/**
 * 多 AI 圆桌详情视图（会话元数据 + 全量消息列表）
 */
@Data
public class DiscussionDetailVO implements Serializable {

    private static final long serialVersionUID = 1L;

    private DiscussionSessionVO session;
    private List<DiscussionMessageVO> messages = new ArrayList<DiscussionMessageVO>();
}
