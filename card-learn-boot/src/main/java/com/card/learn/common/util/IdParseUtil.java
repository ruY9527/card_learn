package com.card.learn.common.util;

/**
 * ID 解析工具
 */
public final class IdParseUtil {

    private IdParseUtil() {
    }

    /**
     * 解析 Long 型 ID，兼容 null、"null"、空串等无效值
     *
     * @param value 原始字符串
     * @return 解析后的 Long，无效时返回 null
     */
    public static Long parseLongOrNull(String value) {
        if (value == null || value.trim().isEmpty() || "null".equalsIgnoreCase(value.trim())) {
            return null;
        }
        try {
            return Long.parseLong(value.trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
