package com.card.learn.common.constant;

/**
 * 教材抽卡流水线阶段枚举（v1.7）
 */
public enum PipelineStage {

    PARSE("PARSE", "parse", 25, "文档解析"),
    CHUNK("CHUNK", "chunk", 45, "噪声过滤与切块"),
    EXTRACT("EXTRACT", "extract", 80, "两阶段AI抽取"),
    VALIDATE("VALIDATE", "validate", 100, "自动质检与分档"),
    COMMIT("COMMIT", "commit", 100, "提交入库");

    private final String code;
    private final String cliCommand;
    private final int progressPercent;
    private final String desc;

    PipelineStage(String code, String cliCommand, int progressPercent, String desc) {
        this.code = code;
        this.cliCommand = cliCommand;
        this.progressPercent = progressPercent;
        this.desc = desc;
    }

    public String getCode() {
        return code;
    }

    public String getCliCommand() {
        return cliCommand;
    }

    public int getProgressPercent() {
        return progressPercent;
    }

    public String getDesc() {
        return desc;
    }

    public static PipelineStage fromCode(String code) {
        if (code == null) {
            return null;
        }
        for (PipelineStage stage : values()) {
            if (stage.code.equalsIgnoreCase(code.trim()) || stage.cliCommand.equalsIgnoreCase(code.trim())) {
                return stage;
            }
        }
        return null;
    }
}
