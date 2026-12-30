package com.card.learn.module.ai.discussion.model.dto;

import lombok.Data;

import java.io.Serializable;

/**
 * 多 AI 圆桌参与席位定义
 */
@Data
public class DiscussionParticipantDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 展示名称（如：命题老师 / 审题学霸 / 纠错助教） */
    private String name;

    /** 角色编码（如：TEACHER / CHALLENGER / REVIEWER） */
    private String roleKey;

    /** 该 AI 角色的人格与发言指令 */
    private String personaPrompt;

    /** 绑定的模型档案ID（为空时跟随 MULTI_AGENT 场景默认模型） */
    private Long profileId;

    /** 前端展示用模型别名（冗余快照，便于历史回溯） */
    private String modelLabel;
}
