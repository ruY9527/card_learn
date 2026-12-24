package com.card.learn.module.learning;

import com.card.learn.module.content.model.entity.BizCard;
import com.card.learn.module.learning.model.entity.BizUserProgress;
import com.card.learn.module.learning.model.vo.SmartFilterCardVO;
import com.card.learn.module.learning.smartfilter.SmartFilterCardMatcher;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * v3.3 多维动态筛卡纯计算单测
 */
class SmartFilterCardTest {

    private BizCard card(long id, Long subjectId, String cardType, int difficulty, String front) {
        BizCard c = new BizCard();
        c.setCardId(id);
        c.setSubjectId(subjectId);
        c.setCardType(cardType);
        c.setDifficultyLevel(difficulty);
        c.setFrontContent(front);
        return c;
    }

    private BizUserProgress progress(int status, int failStreak) {
        BizUserProgress p = new BizUserProgress();
        p.setStatus(status);
        p.setFailStreak(failStreak);
        return p;
    }

    @Test
    void combinesStatusFilterWithLimitAndOrdering() {
        List<BizCard> cards = new ArrayList<BizCard>();
        cards.add(card(1L, 10L, "QA", 5, "进程调度"));
        cards.add(card(2L, 10L, "CLOZE", 4, "死锁条件 {{c1::四个}}"));
        cards.add(card(3L, 10L, "QA", 4, "虚拟内存"));
        cards.add(card(4L, 20L, "QA", 3, "TCP 握手"));

        Map<Long, BizUserProgress> progressMap = new HashMap<Long, BizUserProgress>();
        progressMap.put(1L, progress(1, 2));   // 模糊 + 连续失败
        progressMap.put(2L, progress(0, 0));   // 未学
        progressMap.put(3L, progress(2, 0));   // 掌握
        progressMap.put(4L, progress(1, 0));   // 模糊

        // weak = failStreak>=1 或 未学/模糊；按难度降序 + 卡片 ID 升序，limit=2
        List<SmartFilterCardVO> weak = SmartFilterCardMatcher.match(cards, progressMap, "weak", 2);
        assertEquals(2, weak.size());
        assertEquals(1L, weak.get(0).getCardId());
        assertEquals(2L, weak.get(1).getCardId());
        assertEquals(5, weak.get(0).getDifficultyLevel());
        assertEquals(0, weak.get(0).getClozeCount());

        // fuzzy：仅状态=1 的卡片
        List<SmartFilterCardVO> fuzzy = SmartFilterCardMatcher.match(cards, progressMap, "fuzzy", 20);
        assertEquals(2, fuzzy.size());
        assertEquals(1L, fuzzy.get(0).getCardId());
        assertEquals(4L, fuzzy.get(1).getCardId());

        // unlearned：仅未学卡片
        List<SmartFilterCardVO> unlearned = SmartFilterCardMatcher.match(cards, progressMap, "unlearned", 20);
        assertEquals(1, unlearned.size());
        assertEquals(2L, unlearned.get(0).getCardId());
        assertEquals(1, unlearned.get(0).getClozeCount());
    }

    @Test
    void emptyResultBoundary() {
        assertTrue(SmartFilterCardMatcher.match(null, null, "all", 20).isEmpty());
        assertTrue(SmartFilterCardMatcher.match(new ArrayList<BizCard>(), null, "all", 20).isEmpty());
        List<BizCard> cards = new ArrayList<BizCard>();
        cards.add(card(1L, 10L, "QA", 4, "题干"));
        assertTrue(SmartFilterCardMatcher.match(cards, null, "weak", 0).isEmpty());
        Map<Long, BizUserProgress> mastered = new HashMap<Long, BizUserProgress>();
        mastered.put(1L, progress(2, 0));
        assertTrue(SmartFilterCardMatcher.match(cards, mastered, "fuzzy", 20).isEmpty());
        assertEquals(1, SmartFilterCardMatcher.match(cards, null, "unknown-filter", 20).size());
    }
}
