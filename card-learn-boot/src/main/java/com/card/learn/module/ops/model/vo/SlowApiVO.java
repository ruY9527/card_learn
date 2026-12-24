package com.card.learn.module.ops.model.vo;

import lombok.Data;

import java.io.Serializable;

/**
 * 近 24 小时慢接口统计项（v3.1）
 */
@Data
public class SlowApiVO implements Serializable {
    private static final long serialVersionUID = 1L;

    private String requestMethod;
    private String requestUrl;
    private int requestCount;
    /** 平均耗时（毫秒） */
    private long avgExecutionTimeMs;
    /** 最大耗时（毫秒） */
    private long maxExecutionTimeMs;
    private int errorCount;
    /** 错误率（0-100） */
    private double errorRatePercent;
}
