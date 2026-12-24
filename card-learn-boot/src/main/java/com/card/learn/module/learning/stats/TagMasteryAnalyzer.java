package com.card.learn.module.learning.stats;

import com.card.learn.module.learning.algorithm.FsrsAlgorithm;
import com.card.learn.module.learning.algorithm.MemorySchedulerDispatcher;
import com.card.learn.module.learning.algorithm.Sm2ToFsrsMigrator;
import com.card.learn.module.learning.model.entity.BizUserProgress;
import com.card.learn.module.learning.model.vo.WeakTagVO;
import lombok.AllArgsConstructor;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 标签级掌握度与薄弱标签诊断纯计算组件（v3.4）
 * <p>
 * 跨章节聚合每个标签关联的卡片与其用户进度，复用 {@link Sm2ToFsrsMigrator#snapshotWithFsrs}
 * 与 {@link FsrsAlgorithm#retrievability} 计算平均记忆保留率，按薄弱程度降序排列。
 * 无 Spring 依赖，便于单元测试；空数据与安全边界均输出兜底结果。
 */
public final class TagMasteryAnalyzer {

    private static final int DEFAULT_LIMIT = 20;
    private static final int MAX_LIMIT = 100;
    private static final int MASTERED_STATUS = 2;
    private static final int WEAK_FAIL_STREAK = 2;

    private TagMasteryAnalyzer() {
    }

    /**
     * 单行输入：某标签关联的一张卡片及其对应用户进度（可为 null 表示未学）
     */
    @Data
    @AllArgsConstructor
    public static class TagCardRow {
        private Long tagId;
        private String tagName;
        private Long subjectId;
        private Long cardId;
        private BizUserProgress progress;
    }

    public static List<WeakTagVO> build(List<TagCardRow> rows, LocalDateTime now, Integer limit) {
        int safeLimit = limit == null || limit <= 0 ? DEFAULT_LIMIT : Math.min(limit, MAX_LIMIT);
        LocalDateTime anchor = now == null ? LocalDateTime.now() : now;
        if (rows == null || rows.isEmpty()) {
            return new ArrayList<WeakTagVO>();
        }

        Map<Long, WeakTagVO> byTag = new LinkedHashMap<Long, WeakTagVO>();
        Map<Long, Set<Long>> seenCards = new HashMap<Long, Set<Long>>();
        Map<Long, Double> retentionSum = new HashMap<Long, Double>();

        for (TagCardRow row : rows) {
            if (row == null || row.getTagId() == null || row.getCardId() == null) {
                continue;
            }
            WeakTagVO vo = byTag.get(row.getTagId());
            if (vo == null) {
                vo = new WeakTagVO();
                vo.setTagId(row.getTagId());
                vo.setTagName(row.getTagName());
                vo.setSubjectId(row.getSubjectId());
                vo.setTotalCards(0);
                vo.setLearnedCards(0);
                vo.setMasteredCards(0);
                vo.setWeakCards(0);
                vo.setMasteryRatePercent(0.0);
                vo.setAvgRetrievabilityPercent(0.0);
                byTag.put(row.getTagId(), vo);
                seenCards.put(row.getTagId(), new HashSet<Long>());
                retentionSum.put(row.getTagId(), 0.0);
            }

            Set<Long> cards = seenCards.get(row.getTagId());
            if (!cards.add(row.getCardId())) {
                continue;
            }
            vo.setTotalCards(cards.size());

            BizUserProgress progress = row.getProgress();
            int status = progress == null || progress.getStatus() == null ? 0 : progress.getStatus();
            int failStreak = progress == null || progress.getFailStreak() == null ? 0 : progress.getFailStreak();
            if (status >= 1) {
                vo.setLearnedCards(vo.getLearnedCards() + 1);
            }
            if (status == MASTERED_STATUS) {
                vo.setMasteredCards(vo.getMasteredCards() + 1);
            }
            if (status == 0 || failStreak >= WEAK_FAIL_STREAK) {
                vo.setWeakCards(vo.getWeakCards() + 1);
            }

            double rPercent = retrievabilityPercent(progress, anchor);
            retentionSum.put(row.getTagId(), retentionSum.get(row.getTagId()) + rPercent);
        }

        List<WeakTagVO> result = new ArrayList<WeakTagVO>();
        for (Map.Entry<Long, WeakTagVO> entry : byTag.entrySet()) {
            WeakTagVO vo = entry.getValue();
            int total = vo.getTotalCards();
            if (total <= 0) {
                continue;
            }
            vo.setMasteryRatePercent(round1(vo.getMasteredCards() * 100.0 / total));
            vo.setAvgRetrievabilityPercent(round1(retentionSum.get(entry.getKey()) / total));
            result.add(vo);
        }

        Collections.sort(result, new Comparator<WeakTagVO>() {
            @Override
            public int compare(WeakTagVO a, WeakTagVO b) {
                int byMastery = Double.compare(a.getMasteryRatePercent(), b.getMasteryRatePercent());
                if (byMastery != 0) {
                    return byMastery;
                }
                int byRetention = Double.compare(a.getAvgRetrievabilityPercent(), b.getAvgRetrievabilityPercent());
                if (byRetention != 0) {
                    return byRetention;
                }
                int byWeak = Integer.compare(b.getWeakCards(), a.getWeakCards());
                if (byWeak != 0) {
                    return byWeak;
                }
                return Long.compare(a.getTagId() == null ? 0L : a.getTagId(),
                        b.getTagId() == null ? 0L : b.getTagId());
            }
        });
        return result.size() <= safeLimit ? result : new ArrayList<WeakTagVO>(result.subList(0, safeLimit));
    }

    private static double retrievabilityPercent(BizUserProgress progress, LocalDateTime now) {
        if (progress == null) {
            return 0.0;
        }
        BizUserProgress snapshot = Sm2ToFsrsMigrator.snapshotWithFsrs(progress);
        if (snapshot == null) {
            return 0.0;
        }
        Double stability = snapshot.getFsrsStability();
        double safeS = stability == null || stability <= 0 ? FsrsAlgorithm.MIN_STABILITY : stability;
        double elapsed = MemorySchedulerDispatcher.computeElapsedDays(snapshot, now);
        return FsrsAlgorithm.retrievability(elapsed, safeS) * 100.0;
    }

    private static double round1(double value) {
        return Math.round(value * 10.0) / 10.0;
    }
}
