package com.card.learn.module.learning.roadmap;

import com.card.learn.module.learning.model.vo.IcsExportVO;
import com.card.learn.module.learning.model.vo.RoadmapDetailVO;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * RFC 5545 iCalendar (.ics) 纯 Java 导出组件（v3.2）
 * <p>
 * 导出活跃路线图的周里程碑 VEVENT、考前冲刺留白开始日与考试日事件。
 * 严格转义 TEXT 字段中的 {@code \}, {@code ;}, {@code ,}, 换行，杜绝 CRLF 头污染。
 */
public final class IcsCalendarExporter {

    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("yyyyMMdd");
    private static final DateTimeFormatter UTC_STAMP = DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmss'Z'");
    private static final String CRLF = "\r\n";

    private IcsCalendarExporter() {
    }

    public static IcsExportVO export(String title, LocalDate examDate, int sprintReserveDays,
                                     List<RoadmapDetailVO.MilestoneVO> milestones) {
        StringBuilder sb = new StringBuilder();
        sb.append("BEGIN:VCALENDAR").append(CRLF);
        sb.append("VERSION:2.0").append(CRLF);
        sb.append("PRODID:-//CardLearn//Study Roadmap//ZH").append(CRLF);
        sb.append("CALSCALE:GREGORIAN").append(CRLF);
        sb.append("METHOD:PUBLISH").append(CRLF);
        sb.append("X-WR-CALNAME:").append(escapeText(title)).append(CRLF);

        String stamp = java.time.LocalDateTime.now(java.time.ZoneOffset.UTC).format(UTC_STAMP);
        int eventCount = 0;

        if (milestones != null) {
            for (RoadmapDetailVO.MilestoneVO m : milestones) {
                if (m == null || m.getStartDate() == null) {
                    continue;
                }
                LocalDate start = m.getStartDate();
                LocalDate end = m.getEndDate() == null ? start.plusDays(1) : m.getEndDate().plusDays(1);
                String summary = "第 " + m.getWeekIndex() + " 周里程碑 · "
                        + safe(m.getChapterName()) + " · 目标 " + safeInt(m.getTargetCards()) + " 张";
                String desc = "科目：" + safe(m.getSubjectName())
                        + "\n章节：" + safe(m.getChapterName())
                        + "\n目标卡数：" + safeInt(m.getTargetCards());
                appendEvent(sb, "roadmap-milestone-" + m.getMilestoneId() + "@cardlearn", stamp,
                        start, end, summary, desc);
                eventCount++;
            }
        }

        if (examDate != null) {
            int reserve = Math.max(0, sprintReserveDays);
            LocalDate sprintStart = examDate.minusDays(reserve);
            appendEvent(sb, "roadmap-sprint-start-" + DATE_FMT.format(examDate) + "@cardlearn", stamp,
                    sprintStart, sprintStart.plusDays(1),
                    "考前冲刺留白开始 · " + safe(title),
                    "距考试日 " + reserve + " 天，进入冲刺查漏补缺阶段");
            eventCount++;

            appendEvent(sb, "roadmap-exam-day-" + DATE_FMT.format(examDate) + "@cardlearn", stamp,
                    examDate, examDate.plusDays(1),
                    "考试日 · " + safe(title),
                    "目标考试日期 " + DATE_FMT.format(examDate));
            eventCount++;
        }

        sb.append("END:VCALENDAR").append(CRLF);

        IcsExportVO vo = new IcsExportVO();
        vo.setFileName("card-learn-roadmap-" + (examDate == null ? "plan" : DATE_FMT.format(examDate)) + ".ics");
        vo.setContent(sb.toString());
        vo.setMimeType("text/calendar;charset=utf-8");
        vo.setEventCount(eventCount);
        return vo;
    }

    private static void appendEvent(StringBuilder sb, String uid, String stamp,
                                    LocalDate start, LocalDate end, String summary, String description) {
        sb.append("BEGIN:VEVENT").append(CRLF);
        sb.append("UID:").append(uid).append(CRLF);
        sb.append("DTSTAMP:").append(stamp).append(CRLF);
        sb.append("DTSTART;VALUE=DATE:").append(start.format(DATE_FMT)).append(CRLF);
        sb.append("DTEND;VALUE=DATE:").append(end.format(DATE_FMT)).append(CRLF);
        sb.append("SUMMARY:").append(escapeText(summary)).append(CRLF);
        sb.append("DESCRIPTION:").append(escapeText(description)).append(CRLF);
        sb.append("END:VEVENT").append(CRLF);
    }

    /** RFC 5545 TEXT 转义：先处理反斜杠，再规整换行，最后转义 ; 与 , */
    public static String escapeText(String raw) {
        if (raw == null) {
            return "";
        }
        String text = raw.replace("\\", "\\\\")
                .replace("\r\n", "\n")
                .replace("\r", "\n")
                .replace("\n", "\\n")
                .replace(";", "\\;")
                .replace(",", "\\,");
        return text;
    }

    private static String safe(String value) {
        return value == null ? "" : value;
    }

    private static String safeInt(Integer value) {
        return value == null ? "0" : String.valueOf(value);
    }
}
