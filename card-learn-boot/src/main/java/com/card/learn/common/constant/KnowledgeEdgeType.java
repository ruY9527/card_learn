package com.card.learn.common.constant;

/**
 * 知识图谱关联边类型枚举（v2.0）
 */
public enum KnowledgeEdgeType {
    PREREQUISITE("PREREQUISITE", "前置依赖"),
    CONFUSABLE("CONFUSABLE", "易混对比"),
    RELATED("RELATED", "相关考点");

    private final String code;
    private final String label;

    KnowledgeEdgeType(String code, String label) {
        this.code = code;
        this.label = label;
    }

    public String getCode() {
        return code;
    }

    public String getLabel() {
        return label;
    }

    public static KnowledgeEdgeType fromCode(String code) {
        if (code == null || code.trim().isEmpty()) {
            return RELATED;
        }
        String normalized = code.trim().toUpperCase();
        for (KnowledgeEdgeType type : values()) {
            if (type.code.equals(normalized)) {
                return type;
            }
        }
        return RELATED;
    }
}
