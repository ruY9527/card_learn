package com.card.learn.common.constant;

import com.card.learn.common.exception.BusinessException;

/**
 * 考前冲刺快测组卷模式枚举（v1.6）。
 */
public enum QuizMode {

    /** 薄弱优先 */
    WEAK_FIRST("WEAK_FIRST", "薄弱优先"),

    /** 按章节 */
    CHAPTER("CHAPTER", "按章节"),

    /** 按卡组/收藏夹 */
    DECK("DECK", "按卡组"),

    /** 随机 */
    RANDOM("RANDOM", "随机");

    private final String code;

    private final String description;

    QuizMode(String code, String description) {
        this.code = code;
        this.description = description;
    }

    public String getCode() {
        return code;
    }

    public String getDescription() {
        return description;
    }

    /** 严格解析；非法模式直接抛业务异常，避免魔法字符串入库 */
    public static QuizMode fromCode(String code) {
        if (code == null) {
            throw new BusinessException("请选择组卷模式");
        }
        for (QuizMode mode : values()) {
            if (mode.code.equalsIgnoreCase(code.trim())) {
                return mode;
            }
        }
        throw new BusinessException("不支持的组卷模式: " + code);
    }
}
