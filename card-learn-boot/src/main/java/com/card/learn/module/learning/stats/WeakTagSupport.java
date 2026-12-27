package com.card.learn.module.learning.stats;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.card.learn.common.constant.AppConstants;
import com.card.learn.common.util.Preconditions;
import com.card.learn.module.content.model.entity.BizCard;
import com.card.learn.module.content.model.entity.BizCardTag;
import com.card.learn.module.content.model.entity.BizTag;
import com.card.learn.module.content.service.IBizCardService;
import com.card.learn.module.content.service.IBizCardTagService;
import com.card.learn.module.content.service.IBizTagService;
import com.card.learn.module.learning.mapper.BizUserProgressMapper;
import com.card.learn.module.learning.model.entity.BizUserProgress;
import com.card.learn.module.learning.model.vo.WeakTagVO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 薄弱标签诊断数据源聚合支撑组件（v3.4）
 * <p>
 * 采集当前登录用户的已审批卡片、标签关联与学习进度，交由 {@link TagMasteryAnalyzer} 纯计算；
 * 身份统一来自 SecurityUtils，严禁 SQL 拼接，避免跨用户读取进度。
 */
@Component
@RequiredArgsConstructor
public class WeakTagSupport {

    private final IBizTagService tagService;
    private final IBizCardTagService cardTagService;
    private final IBizCardService cardService;
    private final BizUserProgressMapper progressMapper;

    public List<WeakTagVO> weakTags(Long userId, Long subjectId, Integer limit) {
        Preconditions.requireUser(userId);

        List<BizCard> approvedCards = cardService.lambdaQuery()
                .select(BizCard::getCardId, BizCard::getSubjectId)
                .eq(BizCard::getAuditStatus, AppConstants.AUDIT_APPROVED)
                .list();
        Map<Long, BizCard> cardMap = new HashMap<Long, BizCard>();
        for (BizCard card : approvedCards) {
            if (card.getCardId() != null) {
                cardMap.put(card.getCardId(), card);
            }
        }
        if (cardMap.isEmpty()) {
            return new ArrayList<WeakTagVO>();
        }

        List<BizTag> tags = tagService.list(new LambdaQueryWrapper<BizTag>()
                .eq(subjectId != null, BizTag::getSubjectId, subjectId));
        Map<Long, BizTag> tagMap = new HashMap<Long, BizTag>();
        for (BizTag tag : tags) {
            if (tag.getTagId() != null) {
                tagMap.put(tag.getTagId(), tag);
            }
        }
        if (tagMap.isEmpty()) {
            return new ArrayList<WeakTagVO>();
        }

        List<BizUserProgress> progresses = progressMapper.selectList(
                new LambdaQueryWrapper<BizUserProgress>().eq(BizUserProgress::getUserId, userId));
        Map<Long, BizUserProgress> progressMap = new HashMap<Long, BizUserProgress>();
        for (BizUserProgress progress : progresses) {
            if (progress.getCardId() != null) {
                progressMap.put(progress.getCardId(), progress);
            }
        }

        List<BizCardTag> relations = cardTagService.list(new LambdaQueryWrapper<BizCardTag>());
        List<TagMasteryAnalyzer.TagCardRow> rows = new ArrayList<TagMasteryAnalyzer.TagCardRow>();
        for (BizCardTag rel : relations) {
            if (rel == null || rel.getCardId() == null || rel.getTagId() == null) {
                continue;
            }
            BizCard card = cardMap.get(rel.getCardId());
            BizTag tag = tagMap.get(rel.getTagId());
            if (card == null || tag == null) {
                continue;
            }
            rows.add(new TagMasteryAnalyzer.TagCardRow(
                    tag.getTagId(), tag.getTagName(), tag.getSubjectId(),
                    rel.getCardId(), progressMap.get(rel.getCardId())));
        }
        return TagMasteryAnalyzer.build(rows, LocalDateTime.now(), limit);
    }
}
