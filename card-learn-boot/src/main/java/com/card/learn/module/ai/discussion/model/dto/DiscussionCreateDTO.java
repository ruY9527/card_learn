package com.card.learn.module.ai.discussion.model.dto;

import lombok.Data;

import java.io.Serializable;
import java.util.List;

/**
 * 创建多 AI 自主协同圆桌会话请求
 */
@Data
public class DiscussionCreateDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 讨论议题或题目内容（1-2000字） */
    private String topic;

    /** 可选会话标题（缺省自动截取议题前缀） */
    private String title;

    /** 协作剧本编码（EXAM_TRIO / DEBATE / FEYNMAN_DUO / CUSTOM） */
    private String scriptCode;

    /** 可选绑定知识点卡片ID */
    private Long cardId;

    /** 可选绑定科目ID */
    private Long subjectId;

    /** 最大讨论轮数（受管理员 maxRoundsLimit 约束） */
    private Integer maxRounds;

    /** 参与 AI 席位列表（留空时按 scriptCode 自动装载默认剧本席位） */
    private List<DiscussionParticipantDTO> participants;
}
