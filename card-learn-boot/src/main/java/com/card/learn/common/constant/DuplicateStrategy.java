package com.card.learn.common.constant;

/**
 * 批量导入重复卡片处理策略枚举（v1.7）
 */
public enum DuplicateStrategy {

    SKIP("SKIP", "跳过重复卡片"),
    UPDATE("UPDATE", "更新已有卡片");

    private final String code;
    private final String desc;

    DuplicateStrategy(String code, String desc) {
        this.code = code;
        this.desc = desc;
    }

    public String getCode() {
        return code;
    }

    public String getDesc() {
        return desc;
    }

    public static DuplicateStrategy fromCode(String code) {
        if (code == null || code.trim().isEmpty()) {
            return SKIP;
        }
        for (DuplicateStrategy value : values()) {
            if (value.code.equalsIgnoreCase(code.trim())) {
                return value;
            }
        }
        return SKIP;
    }
}
