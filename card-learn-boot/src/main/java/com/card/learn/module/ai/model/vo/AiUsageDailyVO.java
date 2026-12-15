package com.card.learn.module.ai.model.vo;

import lombok.Data;

import java.io.Serializable;

/**
 * AI 每日调用统计
 */
@Data
public class AiUsageDailyVO implements Serializable {

    private static final long serialVersionUID = 1L;

    private String date;

    private Long requestCount;

    private Long cacheHits;

    private Long promptTokens;

    private Long completionTokens;

    private Long totalTokens;
}
