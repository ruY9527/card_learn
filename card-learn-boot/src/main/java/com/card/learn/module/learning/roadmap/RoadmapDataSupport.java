package com.card.learn.module.learning.roadmap;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.card.learn.common.constant.AppConstants;
import com.card.learn.module.content.model.entity.BizCard;
import com.card.learn.module.content.model.entity.BizSubject;
import com.card.learn.module.content.model.vo.ChapterTreeVO;
import com.card.learn.module.content.service.IBizCardService;
import com.card.learn.module.content.service.IBizChapterService;
import com.card.learn.module.content.service.IBizSubjectService;
import com.card.learn.module.learning.mapper.BizUserProgressMapper;
import com.card.learn.module.learning.model.entity.BizUserProgress;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 备考路线图数据聚合支撑组件（v1.9，保持 StudyRoadmapServiceImpl 精简）
 */
@Component
@RequiredArgsConstructor
public class RoadmapDataSupport {

    private final BizUserProgressMapper progressMapper;
    private final IBizCardService cardService;
    private final IBizSubjectService subjectService;
    private final IBizChapterService chapterService;

    public Set<Long> loadLearnedCardIds(Long userId) {
        Set<Long> set = new HashSet<Long>();
        List<BizUserProgress> rows = progressMapper.selectList(new LambdaQueryWrapper<BizUserProgress>()
                .select(BizUserProgress::getCardId)
                .eq(BizUserProgress::getUserId, userId)
                .ge(BizUserProgress::getStatus, 1));
        for (BizUserProgress p : rows) {
            if (p.getCardId() != null) {
                set.add(p.getCardId());
            }
        }
        return set;
    }

    public List<AdaptiveRoadmapPlanner.ChapterBucket> buildRemainingBuckets(Long userId, List<Long> subjectIds) {
        Set<Long> learned = loadLearnedCardIds(userId);
        List<AdaptiveRoadmapPlanner.ChapterBucket> buckets = new ArrayList<AdaptiveRoadmapPlanner.ChapterBucket>();
        for (Long subjectId : subjectIds) {
            List<BizCard> cards = cardService.lambdaQuery()
                    .eq(BizCard::getSubjectId, subjectId)
                    .eq(BizCard::getAuditStatus, AppConstants.AUDIT_APPROVED)
                    .list();
            Map<Long, Integer> remainingByChapter = new LinkedHashMap<Long, Integer>();
            int uncategorized = 0;
            for (BizCard c : cards) {
                if (learned.contains(c.getCardId())) {
                    continue;
                }
                if (c.getChapterId() == null) {
                    uncategorized++;
                } else {
                    Integer prev = remainingByChapter.get(c.getChapterId());
                    remainingByChapter.put(c.getChapterId(), (prev == null ? 0 : prev) + 1);
                }
            }
            List<ChapterTreeVO> flat = new ArrayList<ChapterTreeVO>();
            flattenTree(chapterService.tree(subjectId, null), flat);
            for (ChapterTreeVO ch : flat) {
                Integer cnt = remainingByChapter.remove(ch.getChapterId());
                if (cnt != null && cnt > 0) {
                    buckets.add(new AdaptiveRoadmapPlanner.ChapterBucket(subjectId, ch.getChapterId(), ch.getChapterName(), cnt));
                }
            }
            for (Map.Entry<Long, Integer> rest : remainingByChapter.entrySet()) {
                buckets.add(new AdaptiveRoadmapPlanner.ChapterBucket(subjectId, rest.getKey(), "章节#" + rest.getKey(), rest.getValue()));
            }
            if (uncategorized > 0) {
                buckets.add(new AdaptiveRoadmapPlanner.ChapterBucket(subjectId, null, "未归类知识点", uncategorized));
            }
        }
        return buckets;
    }

    public Map<String, Integer> countLearnedBySubjectChapter(List<Long> subjectIds, Set<Long> learnedCardIds) {
        Map<String, Integer> map = new HashMap<String, Integer>();
        if (subjectIds.isEmpty() || learnedCardIds.isEmpty()) {
            return map;
        }
        List<BizCard> cards = cardService.lambdaQuery()
                .select(BizCard::getCardId, BizCard::getSubjectId, BizCard::getChapterId)
                .in(BizCard::getSubjectId, subjectIds)
                .in(BizCard::getCardId, learnedCardIds)
                .list();
        for (BizCard c : cards) {
            String key = c.getSubjectId() + "::" + (c.getChapterId() == null ? "NONE" : c.getChapterId());
            Integer prev = map.get(key);
            map.put(key, (prev == null ? 0 : prev) + 1);
        }
        return map;
    }

    public Map<Long, String> loadSubjectNames(List<Long> subjectIds) {
        Map<Long, String> map = new HashMap<Long, String>();
        if (subjectIds.isEmpty()) {
            return map;
        }
        for (BizSubject s : subjectService.listByIds(subjectIds)) {
            map.put(s.getSubjectId(), s.getSubjectName());
        }
        return map;
    }

    private void flattenTree(List<ChapterTreeVO> nodes, List<ChapterTreeVO> out) {
        if (nodes == null) {
            return;
        }
        for (ChapterTreeVO n : nodes) {
            out.add(n);
            flattenTree(n.getChildren(), out);
        }
    }
}
