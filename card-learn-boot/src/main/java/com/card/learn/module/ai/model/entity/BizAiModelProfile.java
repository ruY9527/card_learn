package com.card.learn.module.ai.model.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 多模型 AI 供应商档案表实体（v7.0）
 */
@Data
@TableName("biz_ai_model_profile")
public class BizAiModelProfile implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(value = "profile_id", type = IdType.AUTO)
    private Long profileId;

    private String profileName;
    private String providerCode;
    private String protocol;
    private String baseUrl;
    private String apiKey;
    private String modelName;
    private BigDecimal temperature;
    private Integer maxTokens;
    private Integer timeoutSeconds;
    private Integer contextWindow;
    private Integer supportsStream;
    private Integer allowLearnerSelect;
    private Integer isDefault;
    private Integer priority;
    private Integer enabled;
    private BigDecimal inputPricePer1m;
    private BigDecimal outputPricePer1m;
    private String remark;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime updateTime;
}
