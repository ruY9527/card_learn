package com.card.learn.module.ai.model.dto;

import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 创建/更新 AI 模型档案 DTO（v7.0）
 */
@Data
public class AiModelProfileDTO implements Serializable {

    private static final long serialVersionUID = 1L;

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
    private Boolean supportsStream;
    private Boolean allowLearnerSelect;
    private Boolean isDefault;
    private Integer priority;
    private Boolean enabled;
    private BigDecimal inputPricePer1m;
    private BigDecimal outputPricePer1m;
    private String remark;
}
