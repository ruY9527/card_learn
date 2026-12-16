package com.card.learn.common.constant;

/**
 * 教材抽卡流水线任务状态枚举（v1.7）
 */
public enum PipelineJobStatus {

    PENDING("PENDING", "排队中"),
    RUNNING("RUNNING", "执行中"),
    COMPLETED("COMPLETED", "已完成"),
    FAILED("FAILED", "失败"),
    CANCELLED("CANCELLED", "已取消");

    private final String code;
    private final String desc;

    PipelineJobStatus(String code, String desc) {
        this.code = code;
        this.desc = desc;
    }

    public String getCode() {
        return code;
    }

    public String getDesc() {
        return desc;
    }

    public static PipelineJobStatus fromCode(String code) {
        if (code == null) {
            return null;
        }
        for (PipelineJobStatus value : values()) {
            if (value.code.equalsIgnoreCase(code.trim())) {
                return value;
            }
        }
        return null;
    }
}
