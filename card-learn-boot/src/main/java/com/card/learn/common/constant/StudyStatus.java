package com.card.learn.common.constant;

/**
 * 学习状态枚举（用户进度 / 复习记录）。
 * <p>对外 JSON 值保持不变（整数 0/1/2），本枚举仅用于消除代码中的魔法值。</p>
 */
public enum StudyStatus {

    /** 未学习 */
    UNLEARNED(0, "未学习"),

    /** 模糊（学习中） */
    VAGUE(1, "模糊"),

    /** 已掌握 */
    MASTERED(2, "已掌握");

    private final int code;

    private final String description;

    StudyStatus(int code, String description) {
        this.code = code;
        this.description = description;
    }

    public int getCode() {
        return code;
    }

    public String getDescription() {
        return description;
    }

    /**
     * 判断是否为已学习（状态大于未学习）
     */
    public static boolean isLearned(Integer status) {
        return status != null && status > UNLEARNED.code;
    }

    /**
     * 判断是否为已掌握
     */
    public static boolean isMastered(Integer status) {
        return status != null && status == MASTERED.code;
    }

    /**
     * 判断是否为模糊状态
     */
    public static boolean isVague(Integer status) {
        return status != null && status == VAGUE.code;
    }

}
