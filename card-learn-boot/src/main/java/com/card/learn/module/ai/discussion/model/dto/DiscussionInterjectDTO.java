package com.card.learn.module.ai.discussion.model.dto;

import lombok.Data;

import java.io.Serializable;

/**
 * 用户暂停并向多 AI 圆桌插话引导请求
 */
@Data
public class DiscussionInterjectDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 学习者插话内容（1-1500字） */
    private String content;

    /** 可选：追加允许讨论的轮数（若原会话已达轮次上限可顺延 +1~2 轮） */
    private Integer extraRounds;
}
