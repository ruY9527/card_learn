package com.card.learn.common.constant;

/**
 * 卡片语义向量状态枚举（v2.0）
 */
public enum EmbeddingStatus {
    PENDING("PENDING", "待计算"),
    READY("READY", "已就绪"),
    FAILED("FAILED", "失败");

    private final String code;
    private final String label;

    EmbeddingStatus(String code, String label) {
        this.code = code;
        this.label = label;
    }

    public String getCode() {
        return code;
    }

    public String getLabel() {
        return label;
    }
}
