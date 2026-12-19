package com.card.learn.common.util;

/**
 * 通用文本截断与数值舍入工具（消除算法/图谱/速查引擎中的重复样板）
 */
public final class TextFormatUtil {

    private TextFormatUtil() {
    }

    /** 折叠换行并按最大长度截断，超出追加省略号 */
    public static String truncateSingleLine(String raw, int maxLen) {
        if (raw == null) {
            return "";
        }
        String single = raw.replaceAll("[\\r\\n]+", " ").trim();
        return single.length() > maxLen ? single.substring(0, maxLen) + "..." : single;
    }

    /** 折叠换行为单行且不截断 */
    public static String singleLine(String raw) {
        if (raw == null) {
            return "";
        }
        return raw.replaceAll("[\\r\\n]+", " ").trim();
    }

    public static double round1(double v) {
        return Math.round(v * 10.0) / 10.0;
    }

    public static double round2(double v) {
        return Math.round(v * 100.0) / 100.0;
    }

    public static double round4(double v) {
        return Math.round(v * 10000.0) / 10000.0;
    }
}
