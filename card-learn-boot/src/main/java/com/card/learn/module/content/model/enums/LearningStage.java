package com.card.learn.module.content.model.enums;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * 全学段学习分类枚举（v6.0，JDK 8 兼容）。
 */
public enum LearningStage {

    MIDDLE("MIDDLE", "初中学习", "中考核心公式、概念与基础突破", 10),
    HIGH("HIGH", "高中学习", "高考高频考点、模型与解题套路", 20),
    COLLEGE("COLLEGE", "大学学习", "期末突击、四六级、高数与专业课", 30),
    POSTGRAD("POSTGRAD", "考研备考", "408 / 308 及多学科深度冲刺", 40),
    CERT("CERT", "职业考证", "考纲标准、法规要点与实务判断", 50),
    GENERAL("GENERAL", "通用学习", "通识技能、语言阅读与长期记忆", 60);

    private final String code;
    private final String label;
    private final String subtitle;
    private final int sortOrder;

    LearningStage(String code, String label, String subtitle, int sortOrder) {
        this.code = code;
        this.label = label;
        this.subtitle = subtitle;
        this.sortOrder = sortOrder;
    }

    public String getCode() {
        return code;
    }

    public String getLabel() {
        return label;
    }

    public String getSubtitle() {
        return subtitle;
    }

    public int getSortOrder() {
        return sortOrder;
    }

    /**
     * 按编码安全解析学段（大小写不敏感，未命中返回 null）。
     */
    public static LearningStage fromCode(String code) {
        if (code == null || code.trim().isEmpty()) {
            return null;
        }
        String normalized = code.trim().toUpperCase();
        for (LearningStage stage : values()) {
            if (stage.code.equals(normalized)) {
                return stage;
            }
        }
        return null;
    }

    /**
     * 按编码解析学段，未命中时回退至默认 POSTGRAD。
     */
    public static LearningStage fromCodeOrDefault(String code) {
        LearningStage stage = fromCode(code);
        return stage != null ? stage : POSTGRAD;
    }

    /**
     * 判断是否为合法学段编码。
     */
    public static boolean isValidCode(String code) {
        return fromCode(code) != null;
    }

    public static List<LearningStage> orderedList() {
        return Collections.unmodifiableList(Arrays.asList(values()));
    }
}
