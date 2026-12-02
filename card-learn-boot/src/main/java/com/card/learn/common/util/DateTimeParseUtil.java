package com.card.learn.common.util;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;

/**
 * 日期时间解析工具
 * <p>
 * 客户端（iOS/小程序/Web）提交的复习时间可能是多种格式，统一在此做兜底解析，
 * 避免解析逻辑散落在 Service 内部。仅使用 JDK 8 提供的 API。
 * </p>
 */
public final class DateTimeParseUtil {

    /** "yyyy-MM-dd HH:mm:ss" 格式 */
    private static final DateTimeFormatter PATTERN_SPACE =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    /** "yyyy-MM-dd'T'HH:mm:ss" 格式 */
    private static final DateTimeFormatter PATTERN_ISO_LOCAL =
            DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss");

    private DateTimeParseUtil() {
    }

    /**
     * 解析多种格式的日期时间字符串为系统默认时区的 LocalDateTime。
     * <p>
     * 依次尝试 yyyy-MM-dd HH:mm:ss、yyyy-MM-dd'T'HH:mm:ss、ISO_ZONED_DATE_TIME。
     * 带时区的输入会换算到系统默认时区，避免直接截断丢失偏移量。
     * </p>
     *
     * @param timeStr 日期时间字符串
     * @return 解析结果；无法解析时抛出 {@link java.time.format.DateTimeParseException}
     */
    public static LocalDateTime parseFlexible(String timeStr) {
        try {
            return LocalDateTime.parse(timeStr, PATTERN_SPACE);
        } catch (RuntimeException ignored) {
            // 继续尝试下一种格式
        }
        try {
            return LocalDateTime.parse(timeStr, PATTERN_ISO_LOCAL);
        } catch (RuntimeException ignored) {
            // 继续尝试 ISO 带时区格式
        }
        return ZonedDateTime.parse(timeStr, DateTimeFormatter.ISO_ZONED_DATE_TIME)
                .withZoneSameInstant(ZoneId.systemDefault())
                .toLocalDateTime();
    }
}
