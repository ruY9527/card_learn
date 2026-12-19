package com.card.learn.common.constant;

/**
 * 研友小组成员角色枚举（v2.1）
 */
public enum StudyGroupRole {
    OWNER("OWNER", "组长"),
    MEMBER("MEMBER", "成员");

    private final String code;
    private final String label;

    StudyGroupRole(String code, String label) {
        this.code = code;
        this.label = label;
    }

    public String getCode() {
        return code;
    }

    public String getLabel() {
        return label;
    }
}
