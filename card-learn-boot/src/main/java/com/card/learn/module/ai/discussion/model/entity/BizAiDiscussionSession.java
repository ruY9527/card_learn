package com.card.learn.module.ai.discussion.model.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * v7.0 多 AI 自主协同对话会话实体
 */
@Data
@TableName("biz_ai_discussion_session")
public class BizAiDiscussionSession implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(value = "discussion_id", type = IdType.AUTO)
    private Long discussionId;

    private Long userId;

    /** ROUNDTABLE / ARENA */
    private String sessionType;

    /** 协作剧本编码，如 EXAM_TRIO / DEBATE / FEYNMAN_DUO / CUSTOM */
    private String scriptCode;

    private String title;

    private String topic;

    private Long cardId;

    private Long subjectId;

    /** 参与 AI 席位 JSON 数组 */
    private String participantsJson;

    private Integer maxRounds;

    private Integer currentRound;

    private Integer nextSpeakerIndex;

    /** IDLE / RUNNING / PAUSED / COMPLETED */
    private String status;

    private String summaryText;

    private Integer totalTokens;

    private LocalDateTime lastActiveAt;

    private LocalDateTime createTime;
}
