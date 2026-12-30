package com.card.learn.module.ai.discussion.model.dto;

import lombok.Data;

import java.io.Serializable;

/**
 * 将多 AI 圆桌讨论提炼为复习闪卡请求
 */
@Data
public class DiscussionToCardsDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 目标科目ID（为空时尝试回退会话绑定 subjectId；仍为空时仅返回提炼预览不落库） */
    private Long subjectId;

    /** 期望提炼卡片数量（1-8，默认 3） */
    private Integer maxCards;

    /** 是否直接写入待审核草稿箱（默认 true；false 仅预览） */
    private Boolean saveAsDraft;
}
