package com.card.learn.module.ai.discussion.model.dto;

import lombok.Data;

import java.io.Serializable;

/**
 * v7.0 双模型同题竞技场（Arena）对比请求
 */
@Data
public class ArenaCompareDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 提问或题目内容（1-2000字） */
    private String prompt;

    /** 可选绑定知识点卡片ID */
    private Long cardId;

    /** 左侧参赛模型档案ID */
    private Long leftProfileId;

    /** 右侧参赛模型档案ID */
    private Long rightProfileId;

    /** 可选学段编码 */
    private String stageCode;
}
