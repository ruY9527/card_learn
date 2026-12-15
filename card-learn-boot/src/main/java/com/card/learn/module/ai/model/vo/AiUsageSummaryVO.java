package com.card.learn.module.ai.model.vo;

import lombok.Data;

import java.io.Serializable;

/**
 * AI 调用汇总统计
 */
@Data
public class AiUsageSummaryVO implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long requestCount;

    private Long cacheHits;

    private Long promptTokens;

    private Long completionTokens;

    private Long totalTokens;
}
