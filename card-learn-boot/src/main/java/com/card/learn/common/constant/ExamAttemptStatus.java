package com.card.learn.common.constant;

/**
 * 模考作答会话状态枚举（v2.0）
 */
public enum ExamAttemptStatus {
    IN_PROGRESS("IN_PROGRESS", "答题中"),
    SUBMITTED("SUBMITTED", "已交卷");

    private final String code;
    private final String label;

    ExamAttemptStatus(String code, String label) {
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
