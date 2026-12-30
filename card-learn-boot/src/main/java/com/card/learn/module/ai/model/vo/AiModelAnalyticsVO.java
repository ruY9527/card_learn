package com.card.learn.module.ai.model.vo;

import lombok.Data;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

/**
 * 多模型调用性能、成功率与成本分析看板 VO（v7.0）
 */
@Data
public class AiModelAnalyticsVO implements Serializable {

    private static final long serialVersionUID = 1L;

    private int days;
    private long totalRequests;
    private long totalTokens;
    private long fallbackCount;
    private double overallSuccessRate;
    private double estimatedCost;
    private List<ModelMetricItem> byModel = new ArrayList<ModelMetricItem>();
    private List<SceneMetricItem> byScene = new ArrayList<SceneMetricItem>();

    @Data
    public static class ModelMetricItem implements Serializable {
        private static final long serialVersionUID = 1L;
        private Long profileId;
        private String modelName;
        private long requests;
        private long successCount;
        private double successRate;
        private long avgLatencyMs;
        private long promptTokens;
        private long completionTokens;
        private long totalTokens;
        private double estimatedCost;
    }

    @Data
    public static class SceneMetricItem implements Serializable {
        private static final long serialVersionUID = 1L;
        private String scene;
        private long requests;
        private long totalTokens;
        private double successRate;
        private long avgLatencyMs;
    }
}
