package com.card.learn.common.constant;

/**
 * 卡片导入导出格式枚举（v1.7）
 */
public enum TransferFormat {

    AUTO("AUTO", "自动识别"),
    JSON("JSON", "标准JSON"),
    MARKDOWN("MARKDOWN", "Markdown讲义"),
    ANKI_TSV("ANKI_TSV", "Anki标准TSV"),
    ZIP("ZIP", "全格式ZIP打包");

    private final String code;
    private final String desc;

    TransferFormat(String code, String desc) {
        this.code = code;
        this.desc = desc;
    }

    public String getCode() {
        return code;
    }

    public String getDesc() {
        return desc;
    }

    public static TransferFormat fromCode(String code) {
        if (code == null || code.trim().isEmpty()) {
            return AUTO;
        }
        String normalized = code.trim().toUpperCase();
        for (TransferFormat value : values()) {
            if (value.code.equals(normalized)) {
                return value;
            }
        }
        return null;
    }
}
