package com.card.learn.module.ai.model.vo;

import lombok.Data;

import java.io.Serializable;
import java.util.List;

/**
 * AI Token 消耗概览 VO
 */
@Data
public class AiUsageStatsVO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 今日消耗 Token */
    private Long todayTokens;

    /** 今日调用次数 */
    private Long todayRequests;

    /** 今日缓存命中次数 */
    private Long todayCacheHits;

    /** 近 7 日消耗 Token */
    private Long last7DayTokens;

    /** 近 7 日调用次数 */
    private Long last7DayRequests;

    /** 近 7 日缓存命中次数 */
    private Long last7DayCacheHits;

    /** 今日明细 */
    private AiUsageSummaryVO today;

    /** 近 7 日明细 */
    private AiUsageSummaryVO last7Days;

    /** 近 7 日逐日明细 */
    private List<AiUsageDailyVO> daily;
}
