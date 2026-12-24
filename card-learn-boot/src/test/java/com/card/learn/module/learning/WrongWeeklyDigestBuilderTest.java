package com.card.learn.module.learning;

import com.card.learn.module.learning.model.vo.SubjectWrongCountVO;
import com.card.learn.module.learning.model.vo.WrongCardVO;
import com.card.learn.module.learning.model.vo.WrongWeeklyDigestVO;
import com.card.learn.module.learning.wrongbook.WrongWeeklyDigestBuilder;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * v3.2 个人错题复盘周报纯计算单测
 */
class WrongWeeklyDigestBuilderTest {

    private WrongCardVO card(long id, long subjectId, String subjectName, String front,
                             int failStreak, LocalDateTime studyTime) {
        WrongCardVO c = new WrongCardVO();
        c.setCardId(id);
        c.setSubjectId(subjectId);
        c.setSubjectName(subjectName);
        c.setFrontContent(front);
        c.setFailStreak(failStreak);
        c.setLastStudyTime(studyTime);
        return c;
    }

    private SubjectWrongCountVO subjectCount(long id, String name, int count) {
        SubjectWrongCountVO s = new SubjectWrongCountVO();
        s.setSubjectId(id);
        s.setSubjectName(name);
        s.setCount(count);
        return s;
    }

    @Test
    void aggregatesSubjectSharesAndTopFiveOrdering() {
        LocalDate today = LocalDate.of(2026, 12, 24);
        LocalDateTime inWindow = today.atTime(10, 0);
        List<WrongCardVO> cards = new ArrayList<WrongCardVO>();
        cards.add(card(1L, 1L, "数据结构", "栈与队列", 2, inWindow));
        cards.add(card(2L, 1L, "数据结构", "二叉树遍历", 5, inWindow));
        cards.add(card(3L, 2L, "操作系统", "进程调度", 3, inWindow));
        cards.add(card(4L, 2L, "操作系统", "死锁条件", 4, inWindow));
        cards.add(card(5L, 3L, "计网", "TCP 三次握手", 6, inWindow));
        cards.add(card(6L, 3L, "计网", "子网划分", 7, inWindow));
        cards.add(card(7L, 1L, "数据结构", "快排复杂度", 1, inWindow));

        List<SubjectWrongCountVO> counts = new ArrayList<SubjectWrongCountVO>();
        counts.add(subjectCount(1L, "数据结构", 30));
        counts.add(subjectCount(2L, "操作系统", 10));
        counts.add(subjectCount(3L, "计网", 10));

        WrongWeeklyDigestVO vo = WrongWeeklyDigestBuilder.build(cards, counts, today);
        assertEquals("2026-12-18", vo.getRangeStart());
        assertEquals("2026-12-24", vo.getRangeEnd());
        assertEquals(7, vo.getTotalWrongCount());
        assertEquals(7, vo.getRecentWrongCount());
        assertEquals(6, vo.getRepeatFailCount());
        assertEquals(3, vo.getSubjectShares().size());
        assertEquals(60.0, vo.getSubjectShares().get(0).getPercent());
        assertEquals(20.0, vo.getSubjectShares().get(1).getPercent());

        assertEquals(5, vo.getTopRepeatCards().size());
        assertEquals(6L, vo.getTopRepeatCards().get(0).getCardId());  // failStreak=7
        assertEquals(5L, vo.getTopRepeatCards().get(1).getCardId());  // failStreak=6
        assertEquals(2L, vo.getTopRepeatCards().get(2).getCardId());  // failStreak=5
        assertEquals(4L, vo.getTopRepeatCards().get(3).getCardId());  // failStreak=4
        assertEquals(3L, vo.getTopRepeatCards().get(4).getCardId());  // failStreak=3
        assertEquals((6 + 6) / 7, vo.getSuggestedDailyCards());
        assertTrue(vo.getAdvice().contains("连续失败"));
    }

    @Test
    void fallbackForEmptyData() {
        WrongWeeklyDigestVO vo = WrongWeeklyDigestBuilder.build(null, null, LocalDate.of(2026, 12, 24));
        assertEquals(0, vo.getTotalWrongCount());
        assertEquals(0, vo.getRecentWrongCount());
        assertEquals(0, vo.getRepeatFailCount());
        assertEquals(0, vo.getSuggestedDailyCards());
        assertTrue(vo.getSubjectShares().isEmpty());
        assertTrue(vo.getTopRepeatCards().isEmpty());
        assertTrue(vo.getAdvice().contains("暂无错题"));
    }

    @Test
    void excludesOutOfWindowCardsFromRecentCount() {
        LocalDate today = LocalDate.of(2026, 12, 24);
        List<WrongCardVO> cards = new ArrayList<WrongCardVO>();
        cards.add(card(1L, 1L, "数学", "极限", 3, today.minusDays(2).atTime(9, 0)));
        cards.add(card(2L, 1L, "数学", "导数", 2, today.minusDays(20).atTime(9, 0)));
        WrongWeeklyDigestVO vo = WrongWeeklyDigestBuilder.build(cards, null, today);
        assertEquals(2, vo.getTotalWrongCount());
        assertEquals(1, vo.getRecentWrongCount());
        assertEquals(2, vo.getRepeatFailCount());
    }
}
