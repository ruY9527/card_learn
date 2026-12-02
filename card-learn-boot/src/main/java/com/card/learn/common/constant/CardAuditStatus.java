package com.card.learn.common.constant;

/**
 * 卡片审批状态枚举。
 * <p>对外 JSON 值保持不变（字符串 "0"/"1"/"2"），本枚举仅用于消除代码中的魔法值。</p>
 */
public enum CardAuditStatus {

    /** 待审批 */
    PENDING("0", "待审批"),

    /** 审批通过 */
    APPROVED("1", "审批通过"),

    /** 审批拒绝 */
    REJECTED("2", "审批拒绝");

    private final String code;

    private final String description;

    CardAuditStatus(String code, String description) {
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
     * 判断给定状态码是否为待审批
     */
    public static boolean isPending(String code) {
        return PENDING.code.equals(code);
    }

    /**
     * 判断给定状态码是否为审批通过
     */
    public static boolean isApproved(String code) {
        return APPROVED.code.equals(code);
    }

    /**
     * 判断给定状态码是否为审批拒绝
     */
    public static boolean isRejected(String code) {
        return REJECTED.code.equals(code);
    }

}
