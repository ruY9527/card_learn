package com.card.learn.common.constant;

/**
 * 存量题库健康度问题类型枚举（v1.7）
 */
public enum CardIssueType {

    GARBLED_TEXT("GARBLED_TEXT", "疑似乱码或OCR脏字符"),
    CONTENT_TOO_SHORT("CONTENT_TOO_SHORT", "正反面内容过短"),
    CONTENT_TOO_LONG("CONTENT_TOO_LONG", "反面内容过长"),
    BROKEN_LATEX("BROKEN_LATEX", "LaTeX公式定界符未闭合"),
    INVALID_CLOZE("INVALID_CLOZE", "挖空卡片语法无效"),
    DUPLICATE_FRONT("DUPLICATE_FRONT", "同科目正面标题重复"),
    MISSING_CHAPTER("MISSING_CHAPTER", "尚未归属章节"),
    BROKEN_RESOURCE_LINK("BROKEN_RESOURCE_LINK", "扩展资料外链失效");

    private final String code;
    private final String desc;

    CardIssueType(String code, String desc) {
        this.code = code;
        this.desc = desc;
    }

    public String getCode() {
        return code;
    }

    public String getDesc() {
        return desc;
    }

    public static CardIssueType fromCode(String code) {
        if (code == null || code.trim().isEmpty()) {
            return null;
        }
        for (CardIssueType value : values()) {
            if (value.code.equalsIgnoreCase(code.trim())) {
                return value;
            }
        }
        return null;
    }
}
