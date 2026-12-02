package com.card.learn.common.constant;

/**
 * 用户状态枚举。
 * <p>对外 JSON 值保持不变（字符串 "0"/"1"），本枚举仅用于消除代码中的魔法值。</p>
 */
public enum UserStatus {

    /** 正常 */
    ACTIVE("0", "正常"),

    /** 停用 */
    DISABLED("1", "停用");

    private final String code;

    private final String description;

    UserStatus(String code, String description) {
        this.code = code;
        this.description = description;
    }

    public String getCode() {
        return code;
    }

    public String getDescription() {
        return description;
    }

    /**
     * 判断给定状态码是否表示账号正常
     */
    public static boolean isActive(String code) {
        return ACTIVE.code.equals(code);
    }

    /**
     * 判断给定状态码是否表示账号停用
     */
    public static boolean isDisabled(String code) {
        return DISABLED.code.equals(code);
    }

}
