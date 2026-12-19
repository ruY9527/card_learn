package com.card.learn.common.constant;

/**
 * 真题/模拟卷题目类型枚举（v2.0）
 */
public enum QuestionType {
    SINGLE("SINGLE", "单选题"),
    MULTIPLE("MULTIPLE", "多选题"),
    ESSAY("ESSAY", "简答题");

    private final String code;
    private final String label;

    QuestionType(String code, String label) {
        this.code = code;
        this.label = label;
    }

    public String getCode() {
        return code;
    }

    public String getLabel() {
        return label;
    }

    public static QuestionType fromCode(String code) {
        if (code == null || code.trim().isEmpty()) {
            return SINGLE;
        }
        String normalized = code.trim().toUpperCase();
        for (QuestionType type : values()) {
            if (type.code.equals(normalized)) {
                return type;
            }
        }
        return SINGLE;
    }
}
