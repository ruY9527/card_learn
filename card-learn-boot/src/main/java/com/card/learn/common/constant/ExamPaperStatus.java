package com.card.learn.common.constant;

/**
 * 真题/模拟试卷状态枚举（v2.0）
 */
public enum ExamPaperStatus {
    DRAFT("DRAFT", "草稿"),
    PUBLISHED("PUBLISHED", "已发布"),
    ARCHIVED("ARCHIVED", "已归档");

    private final String code;
    private final String label;

    ExamPaperStatus(String code, String label) {
        this.code = code;
        this.label = label;
    }

    public String getCode() {
        return code;
    }

    public String getLabel() {
        return label;
    }

    public static ExamPaperStatus fromCode(String code) {
        if (code == null || code.trim().isEmpty()) {
            return DRAFT;
        }
        String normalized = code.trim().toUpperCase();
        for (ExamPaperStatus status : values()) {
            if (status.code.equals(normalized)) {
                return status;
            }
        }
        return DRAFT;
    }
}
