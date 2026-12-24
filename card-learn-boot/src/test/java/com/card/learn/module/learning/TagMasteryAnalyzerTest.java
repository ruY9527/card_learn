package com.card.learn.module.learning;

import com.card.learn.module.learning.model.entity.BizUserProgress;
import com.card.learn.module.learning.model.vo.WeakTagVO;
import com.card.learn.module.learning.stats.TagMasteryAnalyzer;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * v3.4 标签级掌握度与薄弱标签诊断纯计算单测
 */
class TagMasteryAnalyzerTest {

    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 24, 12, 0);

    private BizUserProgress progress(int status, int failStreak, double stability) {
        BizUserProgress p = new BizUserProgress();
        p.setStatus(status);
        p.setFailStreak(failStreak);
        p.setFsrsStability(stability);
        p.setFsrsDifficulty(5.0);
        p.setLastReviewTime(NOW);
        p.setUpdateTime(NOW);
        return p;
    }

    private TagMasteryAnalyzer.TagCardRow row(long tagId, String name, long cardId, BizUserProgress p) {
        return new TagMasteryAnalyzer.TagCardRow(tagId, name, 1L, cardId, p);
    }

    @Test
    void aggregatesCrossChapterTagMasteryAndRetention() {
        List<TagMasteryAnalyzer.TagCardRow> rows = new ArrayList<TagMasteryAnalyzer.TagCardRow>();
        rows.add(row(10L, "死锁", 1L, progress(2, 0, 10.0)));
        rows.add(row(10L, "死锁", 2L, progress(1, 0, 5.0)));
        rows.add(row(10L, "死锁", 3L, null));

        List<WeakTagVO> result = TagMasteryAnalyzer.build(rows, NOW, 20);
        assertEquals(1, result.size());
        WeakTagVO vo = result.get(0);
        assertEquals("死锁", vo.getTagName());
        assertEquals(3, vo.getTotalCards());
        assertEquals(2, vo.getLearnedCards());
        assertEquals(1, vo.getMasteredCards());
        assertEquals(1, vo.getWeakCards());
        assertEquals(33.3, vo.getMasteryRatePercent(), 0.01);
        // 两张已学卡 elapsed=0 -> R=100，未学卡 R=0，均值 (100+100+0)/3 = 66.7
        assertEquals(66.7, vo.getAvgRetrievabilityPercent(), 0.01);
    }

    @Test
    void countsHighFailStreakAsWeakEvenWhenLearned() {
        List<TagMasteryAnalyzer.TagCardRow> rows = Arrays.asList(
                row(1L, "TCP", 1L, progress(1, 3, 4.0)),
                row(1L, "TCP", 2L, progress(2, 0, 8.0))
        );
        WeakTagVO vo = TagMasteryAnalyzer.build(rows, NOW, 20).get(0);
        assertEquals(2, vo.getTotalCards());
        assertEquals(1, vo.getWeakCards());
        assertEquals(50.0, vo.getMasteryRatePercent(), 0.01);
    }

    @Test
    void sortsByWeaknessDescendingAndHonorsLimit() {
        List<TagMasteryAnalyzer.TagCardRow> rows = new ArrayList<TagMasteryAnalyzer.TagCardRow>();
        // 标签 1：掌握率 100%
        rows.add(row(1L, "已掌握", 101L, progress(2, 0, 10.0)));
        // 标签 2：掌握率 50%
        rows.add(row(2L, "半掌握", 201L, progress(2, 0, 10.0)));
        rows.add(row(2L, "半掌握", 202L, null));
        // 标签 3：掌握率 0%
        rows.add(row(3L, "全薄弱", 301L, null));
        rows.add(row(3L, "全薄弱", 302L, null));

        List<WeakTagVO> sorted = TagMasteryAnalyzer.build(rows, NOW, 20);
        assertEquals(3, sorted.size());
        assertEquals("全薄弱", sorted.get(0).getTagName());
        assertEquals("半掌握", sorted.get(1).getTagName());
        assertEquals("已掌握", sorted.get(2).getTagName());

        List<WeakTagVO> limited = TagMasteryAnalyzer.build(rows, NOW, 2);
        assertEquals(2, limited.size());
        assertEquals("全薄弱", limited.get(0).getTagName());
    }

    @Test
    void handlesNullAndEmptyInput() {
        assertTrue(TagMasteryAnalyzer.build(null, NOW, 20).isEmpty());
        assertTrue(TagMasteryAnalyzer.build(new ArrayList<TagMasteryAnalyzer.TagCardRow>(), NOW, 20).isEmpty());
    }
}
