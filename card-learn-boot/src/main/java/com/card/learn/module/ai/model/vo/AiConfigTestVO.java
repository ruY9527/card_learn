package com.card.learn.module.ai.model.vo;

import lombok.Data;

import java.io.Serializable;

/**
 * AI 连通性测试结果 VO
 */
@Data
public class AiConfigTestVO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 是否成功 */
    private Boolean success;

    /** 耗时（毫秒） */
    private Long latencyMs;

    /** 实际使用的模型 */
    private String model;

    /** 模型响应文本 */
    private String reply;

    /** 提示信息 */
    private String message;
}
