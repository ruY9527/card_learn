package com.card.learn.common.constant;

/**
 * 社区共创贡献类型枚举（v2.1）
 */
public enum ContributionType {
    CARD_CORRECTION("CARD_CORRECTION", "卡片纠错"),
    GRAPH_EDGE("GRAPH_EDGE", "知识图谱关联"),
    PUBLIC_DECK("PUBLIC_DECK", "公开卡组");

    private final String code;
    private final String label;

    ContributionType(String code, String label) {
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
