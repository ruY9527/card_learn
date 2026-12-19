package com.card.learn.common.constant;

/**
 * 路线图周里程碑状态枚举（v1.9）
 */
public enum MilestoneStatus {

    PENDING("PENDING", "未开始"),
    ON_TRACK("ON_TRACK", "按计划推进"),
    BEHIND("BEHIND", "进度落后"),
    COMPLETED("COMPLETED", "已完成");

    private final String code;
    private final String desc;

    MilestoneStatus(String code, String desc) {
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
