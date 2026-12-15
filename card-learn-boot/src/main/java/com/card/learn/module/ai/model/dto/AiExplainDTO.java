package com.card.learn.module.ai.model.dto;

import lombok.Data;

import javax.validation.constraints.NotNull;
import java.io.Serializable;

/**
 * AI 深入讲解请求 DTO
 */
@Data
public class AiExplainDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    @NotNull(message = "卡片ID不能为空")
    private Long cardId;

    /** 是否强制刷新缓存（仅管理员生效） */
    private Boolean forceRefresh;
}
