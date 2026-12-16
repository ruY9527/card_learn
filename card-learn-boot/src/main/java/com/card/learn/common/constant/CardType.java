package com.card.learn.common.constant;

/**
 * 卡片类型枚举（v1.6）。
 * <p>对外 JSON 值保持字符串 QA / CLOZE，NULL 或未知值一律按 QA 兼容老客户端。</p>
 */
public enum CardType {

    /** 问答卡（默认） */
    QA("QA", "问答卡"),

    /** 挖空卡 */
    CLOZE("CLOZE", "挖空卡");

    private final String code;

    private final String description;

    CardType(String code, String description) {
        this.code = code;
        this.description = description;
    }

    public String getCode() {
        return code;
    }

    public String getDescription() {
        return description;
    }

    /** 解析卡片类型；空值/未知值回退 QA，保证存量数据兼容 */
    public static CardType fromCode(String code) {
        if (code == null) {
            return QA;
        }
        for (CardType type : values()) {
            if (type.code.equalsIgnoreCase(code.trim())) {
                return type;
            }
        }
        return QA;
    }

    /** 判定给定值是否为挖空卡 */
    public static boolean isCloze(String code) {
        return CLOZE == fromCode(code);
    }

    /** 判定给定值是否合法 */
    public static boolean isValid(String code) {
        if (code == null) {
            return true;
        }
        for (CardType type : values()) {
            if (type.code.equals(code.trim())) {
                return true;
            }
        }
        return false;
    }
}
