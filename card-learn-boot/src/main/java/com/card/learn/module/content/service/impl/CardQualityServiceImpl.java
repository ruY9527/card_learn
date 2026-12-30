package com.card.learn.module.content.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.card.learn.common.constant.AppConstants;
import com.card.learn.common.constant.CardIssueType;
import com.card.learn.common.exception.BusinessException;
import com.card.learn.common.model.PageResultVO;
import com.card.learn.module.content.mapper.BizCardTagMapper;
import com.card.learn.module.content.mapper.BizSubjectMapper;
import com.card.learn.module.content.model.dto.MergeDuplicateCardsDTO;
import com.card.learn.module.content.model.entity.BizCard;
import com.card.learn.module.content.model.entity.BizCardResource;
import com.card.learn.module.content.model.entity.BizCardTag;
import com.card.learn.module.content.model.entity.BizSubject;
import com.card.learn.module.content.model.vo.CardQualityIssueVO;
import com.card.learn.module.content.model.vo.CardQualityReportVO;
import com.card.learn.module.content.quality.CardHealthScanner;
import com.card.learn.module.content.service.IBizCardResourceService;
import com.card.learn.module.content.service.IBizCardService;
import com.card.learn.module.content.service.ICardQualityService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 存量题库健康度巡检服务实现（v1.7 Phase 4）
 */
@Service
@RequiredArgsConstructor
public class CardQualityServiceImpl implements ICardQualityService {

    private final IBizCardService cardService;
    private final IBizCardResourceService cardResourceService;
    private final BizCardTagMapper cardTagMapper;
    private final BizSubjectMapper subjectMapper;

    @Override
    public CardQualityReportVO getHealthReport(Long subjectId) {
        List<BizCard> cards = loadApprovedCards(subjectId);
        CardHealthScanner.ScanSummary summary = CardHealthScanner.scan(cards);
        appendBrokenResourceIssues(cards, summary);

        CardQualityReportVO vo = new CardQualityReportVO();
        vo.setSubjectId(subjectId);
        vo.setTotalCards(summary.getTotalCards());
        vo.setHealthyCards(summary.getHealthyCards());
        vo.setHealthScore(summary.getHealthScore());
        vo.setIssueCounts(summary.getIssueCounts());
        return vo;
    }

    @Override
    public PageResultVO<CardQualityIssueVO> pageIssues(Long subjectId, String issueType, int pageNum, int pageSize) {
        CardIssueType filterType = CardIssueType.fromCode(issueType);
        List<BizCard> cards = loadApprovedCards(subjectId);
        CardHealthScanner.ScanSummary summary = CardHealthScanner.scan(cards);
        appendBrokenResourceIssues(cards, summary);

        List<CardHealthScanner.DetectedIssue> filtered = new ArrayList<CardHealthScanner.DetectedIssue>();
        for (CardHealthScanner.DetectedIssue issue : summary.getIssues()) {
            if (filterType == null || issue.getIssueType() == filterType) {
                filtered.add(issue);
            }
        }

        int safePage = Math.max(1, pageNum);
        int safeSize = Math.min(100, Math.max(1, pageSize));
        int from = Math.min((safePage - 1) * safeSize, filtered.size());
        int to = Math.min(from + safeSize, filtered.size());
        List<CardHealthScanner.DetectedIssue> slice = filtered.subList(from, to);

        Set<Long> subjectIds = new HashSet<Long>();
        for (CardHealthScanner.DetectedIssue item : slice) {
            if (item.getCard().getSubjectId() != null) {
                subjectIds.add(item.getCard().getSubjectId());
            }
        }
        Map<Long, String> subjectNames = loadSubjectNames(subjectIds);

        List<CardQualityIssueVO> records = new ArrayList<CardQualityIssueVO>();
        for (CardHealthScanner.DetectedIssue item : slice) {
            BizCard card = item.getCard();
            CardQualityIssueVO vo = new CardQualityIssueVO();
            vo.setCardId(card.getCardId());
            vo.setSubjectId(card.getSubjectId());
            vo.setSubjectName(subjectNames.get(card.getSubjectId()));
            vo.setFrontContent(card.getFrontContent());
            vo.setCardType(card.getCardType() == null ? "QA" : card.getCardType());
            vo.setIssueType(item.getIssueType().getCode());
            vo.setIssueDetail(item.getDetail());
            vo.setDuplicateCardIds(item.getDuplicateCardIds());
            records.add(vo);
        }
        return new PageResultVO<CardQualityIssueVO>(records, (long) filtered.size(), (long) safePage, (long) safeSize);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int mergeDuplicates(MergeDuplicateCardsDTO dto) {
        if (dto == null || dto.getKeepCardId() == null
                || dto.getRemoveCardIds() == null || dto.getRemoveCardIds().isEmpty()) {
            throw new BusinessException("请指定保留卡片ID及待合并的冗余卡片ID列表");
        }
        BizCard keepCard = cardService.getById(dto.getKeepCardId());
        if (keepCard == null) {
            throw new BusinessException("保留的目标卡片不存在");
        }

        List<Long> validRemoveIds = new ArrayList<Long>();
        for (Long id : dto.getRemoveCardIds()) {
            if (id != null && !id.equals(dto.getKeepCardId()) && !validRemoveIds.contains(id)) {
                validRemoveIds.add(id);
            }
        }
        if (validRemoveIds.isEmpty()) {
            return 0;
        }

        // 将冗余卡的标签合并到主卡片
        Set<Long> existingTagIds = new HashSet<Long>();
        List<BizCardTag> keepTags = cardTagMapper.selectList(
                new LambdaQueryWrapper<BizCardTag>().eq(BizCardTag::getCardId, dto.getKeepCardId()));
        for (BizCardTag t : keepTags) {
            existingTagIds.add(t.getTagId());
        }

        List<BizCardTag> removeTags = cardTagMapper.selectList(
                new LambdaQueryWrapper<BizCardTag>().in(BizCardTag::getCardId, validRemoveIds));
        for (BizCardTag t : removeTags) {
            if (existingTagIds.add(t.getTagId())) {
                BizCardTag merged = new BizCardTag();
                merged.setCardId(dto.getKeepCardId());
                merged.setTagId(t.getTagId());
                cardTagMapper.insert(merged);
            }
        }

        cardResourceService.migrateResourcesToCard(dto.getKeepCardId(), validRemoveIds);
        cardService.removeByIds(validRemoveIds);
        return validRemoveIds.size();
    }

    @Override
    public Map<String, Object> checkResourceLinks(Long subjectId, Integer maxCheck) {
        List<Long> cardIds = null;
        if (subjectId != null) {
            List<BizCard> cards = loadApprovedCards(subjectId);
            cardIds = new ArrayList<Long>();
            for (BizCard c : cards) {
                cardIds.add(c.getCardId());
            }
            if (cardIds.isEmpty()) {
                Map<String, Object> empty = new HashMap<String, Object>();
                empty.put("checkedCount", 0);
                empty.put("okCount", 0);
                empty.put("brokenCount", 0);
                empty.put("unknownCount", 0);
                empty.put("brokenItems", new ArrayList<Object>());
                return empty;
            }
        }
        return cardResourceService.checkLinksForCardIds(cardIds, maxCheck == null ? 100 : maxCheck);
    }

    private void appendBrokenResourceIssues(List<BizCard> cards, CardHealthScanner.ScanSummary summary) {
        if (cards == null || cards.isEmpty()) {
            return;
        }
        Map<Long, BizCard> cardMap = new HashMap<Long, BizCard>();
        List<Long> cardIds = new ArrayList<Long>();
        for (BizCard c : cards) {
            cardMap.put(c.getCardId(), c);
            cardIds.add(c.getCardId());
        }
        List<BizCardResource> broken = cardResourceService.listBrokenResourcesByCardIds(cardIds);
        if (broken == null || broken.isEmpty()) {
            return;
        }
        int added = 0;
        for (BizCardResource res : broken) {
            BizCard card = cardMap.get(res.getCardId());
            if (card == null) {
                continue;
            }
            String detail = "外链失效 [" + res.getTitle() + "] " + res.getUrl();
            summary.getIssues().add(new CardHealthScanner.DetectedIssue(
                    card, CardIssueType.BROKEN_RESOURCE_LINK, detail, null));
            added++;
        }
        Integer prev = summary.getIssueCounts().get(CardIssueType.BROKEN_RESOURCE_LINK.getCode());
        summary.getIssueCounts().put(CardIssueType.BROKEN_RESOURCE_LINK.getCode(), (prev == null ? 0 : prev) + added);
    }

    private List<BizCard> loadApprovedCards(Long subjectId) {
        return cardService.lambdaQuery()
                .eq(subjectId != null, BizCard::getSubjectId, subjectId)
                .eq(BizCard::getAuditStatus, AppConstants.AUDIT_APPROVED)
                .list();
    }

    private Map<Long, String> loadSubjectNames(Set<Long> subjectIds) {
        Map<Long, String> map = new HashMap<Long, String>();
        if (subjectIds.isEmpty()) {
            return map;
        }
        for (BizSubject s : subjectMapper.selectBatchIds(subjectIds)) {
            map.put(s.getSubjectId(), s.getSubjectName());
        }
        return map;
    }
}
