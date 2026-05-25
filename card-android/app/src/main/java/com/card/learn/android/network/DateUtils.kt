package com.card.learn.android.network

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

object DateUtils {
    fun parseDate(timeStr: String): Date? {
        // Try ISO 8601
        try {
            val isoFormat = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.US)
            isoFormat.timeZone = TimeZone.getTimeZone("UTC")
            return isoFormat.parse(timeStr)
        } catch (_: Exception) {}

        try {
            val isoFormat = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US)
            isoFormat.timeZone = TimeZone.getTimeZone("UTC")
            return isoFormat.parse(timeStr)
        } catch (_: Exception) {}

        // Try standard format
        try {
            val format = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.CHINA)
            return format.parse(timeStr)
        } catch (_: Exception) {}

        try {
            val format = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.CHINA)
            return format.parse(timeStr)
        } catch (_: Exception) {}

        return null
    }

    fun formatRelativeTime(date: Date): String {
        val now = Date()
        val diff = now.time - date.time

        val minutes = (diff / 60000).toInt()
        val hours = (diff / 3600000).toInt()
        val days = (diff / 86400000).toInt()

        return when {
            minutes < 1 -> "刚刚"
            minutes < 60 -> "${minutes}分钟前"
            hours < 24 -> "${hours}小时前"
            days < 7 -> "${days}天前"
            else -> {
                val calendar = Calendar.getInstance()
                calendar.time = date
                val month = calendar.get(Calendar.MONTH) + 1
                val day = calendar.get(Calendar.DAY_OF_MONTH)
                "${month}月${day}日"
            }
        }
    }

    fun formatDisplayTime(timeStr: String): String {
        val date = parseDate(timeStr) ?: return ""
        return formatRelativeTime(date)
    }

    fun todayDateString(): String {
        val format = SimpleDateFormat("yyyy-MM-dd", Locale.CHINA)
        return format.format(Date())
    }
}
