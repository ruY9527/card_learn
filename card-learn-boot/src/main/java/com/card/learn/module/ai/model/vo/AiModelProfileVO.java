package com.card.learn.module.ai.model.vo;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * AI 模型档案视图（v7.0，API Key 严格脱敏）
 */
@Data
public class AiModelProfileVO implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long profileId;
    private String profileName;
    private String providerCode;
    private String protocol;
    private String baseUrl;
    private String apiKeyMasked;
    private boolean apiKeyConfigured;
    private String modelName;
    private BigDecimal temperature;
    private Integer maxTokens;
    private Integer timeoutSeconds;
    private Integer contextWindow;
    private boolean supportsStream;
    private boolean allowLearnerSelect;
    @JsonProperty("isDefault")
    private boolean isDefault;
    private Integer priority;
    private boolean enabled;
    private BigDecimal inputPricePer1m;
    private BigDecimal outputPricePer1m;
    private String remark;
    private LocalDateTime updateTime;
}
