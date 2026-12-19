package com.card.learn.common.constant;

/**
 * 记忆调度算法枚举（v1.9）
 */
public enum SchedulerAlgorithm {

    SM2("SM2", "经典 SM-2 算法"),
    FSRS("FSRS", "FSRS-4.5 下一代记忆算法");

    private final String code;
    private final String desc;

    SchedulerAlgorithm(String code, String desc) {
        this.code = code;
        this.desc = desc;
    }

    public String getCode() {
        return code;
    }

    public String getDesc() {
        return desc;
    }

    public static SchedulerAlgorithm fromCode(String code) {
        if (code == null || code.trim().isEmpty()) {
            return SM2;
        }
        for (SchedulerAlgorithm value : values()) {
            if (value.code.equalsIgnoreCase(code.trim())) {
                return value;
            }
        }
        return SM2;
    }
}
