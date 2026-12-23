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
}
