package com.card.learn.module.content.support;

import com.card.learn.module.content.model.entity.BizChapter;
import com.card.learn.module.content.model.vo.ChapterStatVO;
import com.card.learn.module.content.model.vo.ChapterTreeVO;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 章节树构建与父节点进度聚合工具（纯静态，便于单测）。
 */
public final class ChapterTreeBuilder {

    private static final long ROOT = 0L;

    private ChapterTreeBuilder() {}

    /**
     * 构建树：同级按 orderNum 排序，父节点统计 = 自身 + 全部子孙之和。
     */
    public static List<ChapterTreeVO> build(List<BizChapter> chapters, List<ChapterStatVO> stats) {
        List<ChapterTreeVO> roots = new ArrayList<ChapterTreeVO>();
        if (chapters == null || chapters.isEmpty()) {
            return roots;
        }
        Map<Long, ChapterTreeVO> nodeMap = new HashMap<Long, ChapterTreeVO>();
        Map<Long, ChapterStatVO> statMap = new HashMap<Long, ChapterStatVO>();
        if (stats != null) {
            for (ChapterStatVO stat : stats) {
                if (stat != null && stat.getChapterId() != null) {
                    statMap.put(stat.getChapterId(), stat);
                }
            }
        }
        for (BizChapter chapter : chapters) {
            if (chapter == null || chapter.getChapterId() == null) {
                continue;
            }
            ChapterTreeVO node = new ChapterTreeVO();
            node.setChapterId(chapter.getChapterId());
            node.setSubjectId(chapter.getSubjectId());
            node.setParentId(chapter.getParentId() == null ? 0L : chapter.getParentId());
            node.setChapterName(chapter.getChapterName());
            node.setOrderNum(chapter.getOrderNum());
            node.setDescription(chapter.getDescription());
            ChapterStatVO stat = statMap.get(chapter.getChapterId());
            if (stat != null) {
                node.setTotalCards(stat.getTotalCards());
                node.setMasteredCards(stat.getMasteredCards());
                node.setDueCards(stat.getDueCards());
            }
            nodeMap.put(chapter.getChapterId(), node);
        }
        Set<Long> linked = new HashSet<Long>();
        for (BizChapter chapter : chapters) {
            if (chapter == null || chapter.getChapterId() == null) {
                continue;
            }
            ChapterTreeVO node = nodeMap.get(chapter.getChapterId());
            long parentId = node.getParentId();
            ChapterTreeVO parent = parentId == ROOT ? null : nodeMap.get(parentId);
            if (parent != null && !parent.getChapterId().equals(node.getChapterId())) {
                parent.getChildren().add(node);
                linked.add(node.getChapterId());
            } else {
                roots.add(node);
            }
        }
        Collections.sort(roots, (a, b) -> compareNode(a.getOrderNum(), a.getChapterId(), b.getOrderNum(), b.getChapterId()));
        for (ChapterTreeVO root : roots) {
            sortChildren(root, new HashSet<Long>());
            aggregate(root, new HashSet<Long>());
        }
        return roots;
    }

    /**
     * 取章节自身及全部子孙 ID（含自身），用于按父章节过滤卡片。
     */
    public static List<Long> collectDescendantIds(List<BizChapter> chapters, Long chapterId) {
        List<Long> result = new ArrayList<Long>();
        if (chapterId == null) {
            return result;
        }
        result.add(chapterId);
        if (chapters == null || chapters.isEmpty()) {
            return result;
        }
        Set<Long> visited = new HashSet<Long>();
        visited.add(chapterId);
        collect(chapters, chapterId, result, visited);
        return result;
    }

    private static void collect(List<BizChapter> chapters, Long parentId, List<Long> result, Set<Long> visited) {
        for (BizChapter chapter : chapters) {
            if (chapter == null || chapter.getParentId() == null
                    || !parentId.equals(chapter.getParentId()) || chapter.getChapterId() == null) {
                continue;
            }
            if (visited.add(chapter.getChapterId())) {
                result.add(chapter.getChapterId());
                collect(chapters, chapter.getChapterId(), result, visited);
            }
        }
    }

    private static void sortChildren(ChapterTreeVO node, Set<Long> visiting) {
        if (!visiting.add(node.getChapterId())) {
            return;
        }
        Collections.sort(node.getChildren(), (a, b) ->
                compareNode(a.getOrderNum(), a.getChapterId(), b.getOrderNum(), b.getChapterId()));
        for (ChapterTreeVO child : node.getChildren()) {
            sortChildren(child, visiting);
        }
        visiting.remove(node.getChapterId());
    }

    private static ChapterTreeVO aggregate(ChapterTreeVO node, Set<Long> visiting) {
        if (!visiting.add(node.getChapterId())) {
            return node;
        }
        for (ChapterTreeVO child : node.getChildren()) {
            ChapterTreeVO childStats = aggregate(child, visiting);
            node.setTotalCards(node.getTotalCards() + childStats.getTotalCards());
            node.setMasteredCards(node.getMasteredCards() + childStats.getMasteredCards());
            node.setDueCards(node.getDueCards() + childStats.getDueCards());
        }
        node.setMasteryRate(node.getTotalCards() == 0 ? 0.0
                : Math.round(node.getMasteredCards() * 1000.0 / node.getTotalCards()) / 10.0);
        visiting.remove(node.getChapterId());
        return node;
    }

    private static int compareNode(Integer orderA, Long idA, Integer orderB, Long idB) {
        int a = orderA == null ? 0 : orderA;
        int b = orderB == null ? 0 : orderB;
        if (a != b) {
            return a < b ? -1 : 1;
        }
        return idA.compareTo(idB);
    }
}
