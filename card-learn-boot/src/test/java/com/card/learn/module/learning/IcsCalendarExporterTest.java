package com.card.learn.module.learning;

import com.card.learn.module.learning.model.vo.IcsExportVO;
import com.card.learn.module.learning.model.vo.RoadmapDetailVO;
import com.card.learn.module.learning.roadmap.IcsCalendarExporter;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * v3.2 RFC 5545 .ics 导出与 CRLF 注入防护单测
 */
class IcsCalendarExporterTest {

    private RoadmapDetailVO.MilestoneVO milestone(long id, int week, LocalDate start, LocalDate end,
                                                  String chapter, String subject, int target) {
        RoadmapDetailVO.MilestoneVO m = new RoadmapDetailVO.MilestoneVO();
        m.setMilestoneId(id);
        m.setWeekIndex(week);
        m.setStartDate(start);
        m.setEndDate(end);
        m.setChapterName(chapter);
        m.setSubjectName(subject);
        m.setTargetCards(target);
        return m;
    }

    @Test
    void exportsCalendarHeaderAndExpectedEventCount() {
        List<RoadmapDetailVO.MilestoneVO> list = new ArrayList<RoadmapDetailVO.MilestoneVO>();
        list.add(milestone(1L, 1, LocalDate.of(2026, 12, 24), LocalDate.of(2026, 12, 30), "计算机网络", "408", 30));
        list.add(milestone(2L, 2, LocalDate.of(2026, 12, 31), LocalDate.of(2027, 1, 6), "操作系统", "408", 25));

        IcsExportVO vo = IcsCalendarExporter.export("2027 408 一轮", LocalDate.of(2027, 12, 20), 14, list);
        String content = vo.getContent();

        assertTrue(content.startsWith("BEGIN:VCALENDAR\r\n"));
        assertTrue(content.contains("END:VCALENDAR\r\n"));
        assertTrue(content.contains("VERSION:2.0"));
        assertEquals(2 + 1 + 1, vo.getEventCount());
        assertEquals(vo.getEventCount(), countOccurrences(content, "BEGIN:VEVENT"));
        assertEquals(vo.getEventCount(), countOccurrences(content, "END:VEVENT"));
        assertTrue(content.contains("DTSTART;VALUE=DATE:20261224"));
        assertTrue(content.contains("DTEND;VALUE=DATE:20261231"));
        assertTrue(content.contains("DTSTART;VALUE=DATE:20271206")); // 考前冲刺留白开始日
        assertTrue(content.contains("DTSTART;VALUE=DATE:20271220")); // 考试日
        assertEquals("text/calendar;charset=utf-8", vo.getMimeType());
        assertTrue(vo.getFileName().endsWith(".ics"));
    }

    @Test
    void escapesSpecialCharsAndPreventsCrlfInjection() {
        String raw = "算法\\图论;贪心,DP\r\nINJECTED:evil\n第二行";
        String escaped = IcsCalendarExporter.escapeText(raw);
        assertFalse(escaped.contains("\r"));
        assertFalse(escaped.contains("\n"));
        assertTrue(escaped.contains("\\\\"));
        assertTrue(escaped.contains("\\;"));
        assertTrue(escaped.contains("\\,"));
        assertTrue(escaped.contains("\\n"));

        List<RoadmapDetailVO.MilestoneVO> list = new ArrayList<RoadmapDetailVO.MilestoneVO>();
        list.add(milestone(9L, 1, LocalDate.of(2026, 12, 24), LocalDate.of(2026, 12, 30),
                raw, "科目,;\\测试", 10));
        IcsExportVO vo = IcsCalendarExporter.export("标题;含,特殊\\字符\r\nEVIL:1",
                LocalDate.of(2027, 1, 1), 0, list);
        String content = vo.getContent();

        // 除属性行尾的合法 CRLF 之外，不得出现由用户输入引入的头注入
        assertFalse(content.contains("\r\nINJECTED:evil"));
        assertFalse(content.contains("\r\nEVIL:1"));
        assertEquals(vo.getEventCount(), countOccurrences(content, "BEGIN:VEVENT"));
        for (String line : content.split("\r\n")) {
            assertTrue(line.startsWith("BEGIN:") || line.startsWith("END:")
                    || line.startsWith("VERSION:") || line.startsWith("PRODID:")
                    || line.startsWith("CALSCALE:") || line.startsWith("METHOD:")
                    || line.startsWith("X-WR-") || line.startsWith("UID:")
                    || line.startsWith("DTSTAMP:") || line.startsWith("DTSTART")
                    || line.startsWith("DTEND") || line.startsWith("SUMMARY:")
                    || line.startsWith("DESCRIPTION:"), "unexpected header line: " + line);
        }
    }

    @Test
    void handlesNullAndEmptyInputs() {
        IcsExportVO vo = IcsCalendarExporter.export(null, null, 0, null);
        assertTrue(vo.getContent().startsWith("BEGIN:VCALENDAR"));
        assertTrue(vo.getContent().contains("END:VCALENDAR"));
        assertEquals(0, vo.getEventCount());
    }

    private int countOccurrences(String text, String token) {
        int count = 0;
        int idx = text.indexOf(token);
        while (idx >= 0) {
            count++;
            idx = text.indexOf(token, idx + token.length());
        }
        return count;
    }
}
