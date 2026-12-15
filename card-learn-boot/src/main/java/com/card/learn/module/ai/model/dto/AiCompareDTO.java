package com.card.learn.module.ai.model.dto;

import lombok.Data;

import javax.validation.constraints.NotNull;
import java.io.Serializable;

/**
 * AI 易混对比请求 DTO
 */
@Data
public class AiCompareDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    @NotNull(message = "卡片ID不能为空")
    private Long cardId;
}
