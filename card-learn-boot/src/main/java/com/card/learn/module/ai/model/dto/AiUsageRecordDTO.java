package com.card.learn.module.ai.model.dto;

import lombok.Data;

import java.io.Serializable;

/**
 * AI 调用审计日志记录参数
 */
@Data
public class AiUsageRecordDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 调用用户ID */
    private Long userId;

    /** 场景: CONVERT / EXPLAIN / COMPARE / FEYNMAN / TEST */
    private String scene;

    /** 关联卡片ID */
    private Long cardId;

    /** 模型名称 */
    private String modelName;

    /** 输入 Token */
    private Integer promptTokens;

    /** 输出 Token */
    private Integer completionTokens;

    /** 总 Token */
    private Integer totalTokens;

    /** 耗时（毫秒） */
    private Integer latencyMs;

    /** 是否命中缓存 */
    private Boolean cacheHit;

    /** 是否成功 */
    private Boolean success;

    /** 失败原因摘要 */
    private String errorMsg;

    /** v7.0 命中的模型档案ID（可为空） */
    private Long profileId;

    /** v7.0 是否触发主备故障转移 */
    private Boolean fallbackUsed;
}
