package com.card.learn.module.ai.model.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * AI 调用审计日志表
 */
@Data
@TableName("biz_ai_usage_log")
public class BizAiUsageLog implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    /** 调用用户ID */
    private Long userId;

    /** 场景: CONVERT / EXPLAIN / COMPARE / FEYNMAN / TEST */
    private String scene;

    /** 关联卡片ID */
    private Long cardId;

    /** 模型名称 */
    private String modelName;

    /** 命中的模型档案ID（v7.0） */
    private Long profileId;

    /** 是否触发主备降级（v7.0：0否 1是） */
    private Integer fallbackUsed;

    /** 输入 Token */
    private Integer promptTokens;

    /** 输出 Token */
    private Integer completionTokens;

    /** 总 Token */
    private Integer totalTokens;

    /** 耗时（毫秒） */
    private Integer latencyMs;

    /** 是否命中缓存(0否 1是) */
    private Integer cacheHit;

    /** 是否成功(0否 1是) */
    private Integer success;

    /** 失败原因摘要 */
    private String errorMsg;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;
}
