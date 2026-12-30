package com.card.learn.module.ai.tutor.model.dto;

import lombok.Data;

import java.io.Serializable;

/**
 * 私教追问请求（v3.0）
 */
@Data
public class TutorMessageSendDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 用户追问内容（1-2000 字） */
    private String content;

    /** 可选学段编码（v6.4：MIDDLE/HIGH/COLLEGE/POSTGRAD/CERT/GENERAL），为空时默认回退 POSTGRAD */
    private String stageCode;

    /** v7.0 单条消息临时覆盖的模型档案ID（为空则取会话绑定模型或场景路由） */
    private Long profileId;

    /** v7.0 是否启用 RAG 知识库与错题召回（默认 true） */
    private Boolean useRag;
}
