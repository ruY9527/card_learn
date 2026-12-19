package com.card.learn.common.constant;

/**
 * 推送通道适配器类型枚举（v2.1）
 */
public enum PushProviderType {
    NONE("NONE", "未启用"),
    WECHAT_MINI("WECHAT_MINI", "微信小程序订阅消息"),
    WEBHOOK("WEBHOOK", "通用Webhook");

    private final String code;
    private final String label;

    PushProviderType(String code, String label) {
        this.code = code;
        this.label = label;
    }

    public String getCode() {
        return code;
    }

    public String getLabel() {
        return label;
    }

    public static PushProviderType fromCode(String code) {
        if (code == null || code.trim().isEmpty()) {
            return NONE;
        }
        String upper = code.trim().toUpperCase();
        for (PushProviderType t : values()) {
            if (t.code.equals(upper)) {
                return t;
            }
        }
        return NONE;
    }
}
