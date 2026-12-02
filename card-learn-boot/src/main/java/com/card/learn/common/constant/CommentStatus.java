package com.card.learn.common.constant;

/**
 * 评论 / 回复 / 反馈的处理状态枚举。
 * <p>对外 JSON 值保持不变（字符串 "0"/"1"/"2"），本枚举仅用于消除代码中的魔法值。</p>
 */
public enum CommentStatus {

    /** 待处理（评论待审核、反馈待处理） */
    PENDING("0", "待处理"),

    /** 已处理（审核通过、反馈已回复） */
    PROCESSED("1", "已处理"),

    /** 已删除 */
    DELETED("2", "已删除");

    private final String code;

    private final String description;

    CommentStatus(String code, String description) {
        this.code = code;
        this.description = description;
    }

    public String getCode() {
        return code;
    }

    public String getDescription() {
        return description;
    }

}
