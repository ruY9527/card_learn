package com.card.learn.common.constant;

/**
 * 备考路线图状态枚举（v1.9）
 */
public enum RoadmapStatus {

    ACTIVE("ACTIVE", "进行中"),
    PAUSED("PAUSED", "已暂停"),
    COMPLETED("COMPLETED", "已完成");

    private final String code;
    private final String desc;

    RoadmapStatus(String code, String desc) {
        this.code = code;
        this.desc = desc;
    }

    public String getCode() {
        return code;
    }

    public String getDesc() {
        return desc;
    }
}
