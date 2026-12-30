package com.card.learn.module.content.transfer;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.card.learn.common.constant.AppConstants;
import com.card.learn.common.exception.BusinessException;
import com.card.learn.module.content.mapper.BizCardTagMapper;
import com.card.learn.module.content.mapper.BizChapterMapper;
import com.card.learn.module.content.mapper.BizSubjectMapper;
import com.card.learn.module.content.mapper.BizTagMapper;
import com.card.learn.module.content.mapper.BizTransferLogMapper;
import com.card.learn.module.content.model.dto.CardResourceDTO;
import com.card.learn.module.content.model.entity.BizCard;
import com.card.learn.module.content.model.entity.BizCardResource;
import com.card.learn.module.content.model.entity.BizCardTag;
import com.card.learn.module.content.model.entity.BizChapter;
import com.card.learn.module.content.model.entity.BizSubject;
import com.card.learn.module.content.model.entity.BizTag;
import com.card.learn.module.content.model.entity.BizTransferLog;
import com.card.learn.module.content.model.vo.ImportCardItem;
import com.card.learn.module.content.model.vo.ImportSummaryVO;
import com.card.learn.module.content.service.IBizCardResourceService;
import com.card.learn.module.content.service.IBizCardService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.TimeUnit;

/**
 * 卡片导入导出共享辅助组件（v4.0）：承载导出查询、格式组装、标题解析、日志与卡组导出限流。
 */
@Component
@RequiredArgsConstructor
public class CardTransferExportSupport {

    private static final String DECK_EXPORT_LIMIT_PREFIX = "transfer:deck_export:";
    private static final int DECK_DAILY_EXPORT_LIMIT = 10;

    private final IBizCardService cardService;
    private final IBizCardResourceService cardResourceService;
    private final BizSubjectMapper subjectMapper;
    private final BizChapterMapper chapterMapper;
    private final BizCardTagMapper cardTagMapper;
    private final BizTagMapper tagMapper;
    private final BizTransferLogMapper transferLogMapper;
    private final StringRedisTemplate stringRedisTemplate;

    /** 个人卡组导出每日次数限流 */
    public void checkDeckExportQuota(Long userId) {
        String today = LocalDate.now().format(DateTimeFormatter.BASIC_ISO_DATE);
        String key = DECK_EXPORT_LIMIT_PREFIX + userId + ":" + today;
        Long used = stringRedisTemplate.opsForValue().increment(key);
        if (used != null && used == 1L) {
            stringRedisTemplate.expire(key, 25, TimeUnit.HOURS);
        }
        if (used != null && used > DECK_DAILY_EXPORT_LIMIT) {
            throw new BusinessException("今日个人卡组导出次数已达上限(" + DECK_DAILY_EXPORT_LIMIT + "次)");
        }
    }

    /** 按科目 / 章节 / 标签条件查询已审核卡片 */
    public List<BizCard> queryCardsForExport(Long subjectId, Long chapterId, Long tagId) {
        Set<Long> tagCardIds = null;
        if (tagId != null) {
            List<BizCardTag> rels = cardTagMapper.selectList(
                    new LambdaQueryWrapper<BizCardTag>().eq(BizCardTag::getTagId, tagId));
            tagCardIds = new HashSet<Long>();
            for (BizCardTag rel : rels) {
                tagCardIds.add(rel.getCardId());
            }
            if (tagCardIds.isEmpty()) {
                return Collections.emptyList();
            }
        }
        return cardService.lambdaQuery()
                .eq(subjectId != null, BizCard::getSubjectId, subjectId)
                .eq(chapterId != null, BizCard::getChapterId, chapterId)
                .in(tagCardIds != null, BizCard::getCardId, tagCardIds)
                .eq(BizCard::getAuditStatus, AppConstants.AUDIT_APPROVED)
                .orderByAsc(BizCard::getSubjectId)
                .orderByAsc(BizCard::getChapterId)
                .orderByAsc(BizCard::getCardId)
                .list();
    }

    /** 按卡片 ID 查询已审核卡片（个人卡组导出） */
    public List<BizCard> queryApprovedDeckCards(List<Long> cardIds) {
        if (cardIds == null || cardIds.isEmpty()) {
            return Collections.emptyList();
        }
        return cardService.lambdaQuery()
                .in(BizCard::getCardId, cardIds)
                .eq(BizCard::getAuditStatus, AppConstants.AUDIT_APPROVED)
                .list();
    }

    /** 将卡片实体组装为导出中间结构（含章节路径与标签名） */
    public List<ImportCardItem> convertCardsToItems(List<BizCard> cards) {
        if (cards == null || cards.isEmpty()) {
            return Collections.emptyList();
        }
        List<Long> cardIds = new ArrayList<Long>();
        Set<Long> chapterIds = new HashSet<Long>();
        for (BizCard c : cards) {
            cardIds.add(c.getCardId());
            if (c.getChapterId() != null) {
                chapterIds.add(c.getChapterId());
            }
        }
        Map<Long, List<String>> cardTagsMap = loadCardTagsMap(cardIds);
        Map<Long, String> chapterNameMap = loadChapterPathMap(chapterIds);
        Map<Long, List<BizCardResource>> cardResourcesMap = cardResourceService.mapPublicResourcesByCardIds(cardIds);

        List<ImportCardItem> result = new ArrayList<ImportCardItem>();
        int idx = 0;
        for (BizCard c : cards) {
            ImportCardItem item = new ImportCardItem();
            item.setIndex(idx++);
            item.setFrontContent(c.getFrontContent());
            item.setBackContent(c.getBackContent());
            item.setCardType(c.getCardType() == null ? "QA" : c.getCardType());
            item.setDifficultyLevel(c.getDifficultyLevel() == null ? 3 : c.getDifficultyLevel());
            item.setChapterPath(c.getChapterId() == null ? null : chapterNameMap.get(c.getChapterId()));
            item.setTags(cardTagsMap.containsKey(c.getCardId())
                    ? cardTagsMap.get(c.getCardId()) : Collections.<String>emptyList());
            List<BizCardResource> resEntities = cardResourcesMap.get(c.getCardId());
            if (resEntities != null && !resEntities.isEmpty()) {
                List<CardResourceDTO> resDtos = new ArrayList<CardResourceDTO>();
                for (BizCardResource r : resEntities) {
                    CardResourceDTO rDto = new CardResourceDTO();
                    rDto.setResourceType(r.getResourceType());
                    rDto.setTitle(r.getTitle());
                    rDto.setUrl(r.getUrl());
                    rDto.setPlatform(r.getPlatform());
                    rDto.setStartSeconds(r.getStartSeconds());
                    rDto.setExtractedSummary(r.getExtractedSummary());
                    rDto.setScope(r.getScope());
                    rDto.setSortOrder(r.getSortOrder());
                    resDtos.add(rDto);
                }
                item.setResources(resDtos);
            }
            result.add(item);
        }
        return result;
    }

    /** 解析导出标题（章节优先、科目次之、全部兜底） */
    public String resolveExportTitle(Long subjectId, Long chapterId) {
        if (chapterId != null) {
            BizChapter chapter = chapterMapper.selectById(chapterId);
            if (chapter != null) {
                return chapter.getChapterName();
            }
        }
        if (subjectId != null) {
            BizSubject subject = subjectMapper.selectById(subjectId);
            if (subject != null) {
                return subject.getSubjectName();
            }
        }
        return "card_learn_all";
    }

    /** 记录导入导出审计日志 */
    public void saveTransferLog(Long userId, String direction, String format, String scopeType,
                                Long scopeId, String fileName, ImportSummaryVO summary) {
        BizTransferLog logEntity = new BizTransferLog();
        logEntity.setUserId(userId == null ? 0L : userId);
        logEntity.setDirection(direction);
        logEntity.setFormat(format);
        logEntity.setScopeType(scopeType);
        logEntity.setScopeId(scopeId);
        logEntity.setFileName(fileName);
        logEntity.setTotalCount(summary.getTotal());
        logEntity.setInsertedCount(summary.getInserted());
        logEntity.setUpdatedCount(summary.getUpdated());
        logEntity.setSkippedCount(summary.getSkipped());
        logEntity.setFailedCount(summary.getFailed());
        transferLogMapper.insert(logEntity);
    }

    private Map<Long, List<String>> loadCardTagsMap(List<Long> cardIds) {
        Map<Long, List<String>> map = new HashMap<Long, List<String>>();
        if (cardIds.isEmpty()) {
            return map;
        }
        List<BizCardTag> rels = cardTagMapper.selectList(
                new LambdaQueryWrapper<BizCardTag>().in(BizCardTag::getCardId, cardIds));
        Set<Long> tagIds = new HashSet<Long>();
        for (BizCardTag r : rels) {
            tagIds.add(r.getTagId());
        }
        if (tagIds.isEmpty()) {
            return map;
        }
        Map<Long, String> tagNames = new HashMap<Long, String>();
        for (BizTag t : tagMapper.selectBatchIds(tagIds)) {
            tagNames.put(t.getTagId(), t.getTagName());
        }
        for (BizCardTag r : rels) {
            String name = tagNames.get(r.getTagId());
            if (name == null) {
                continue;
            }
            List<String> bucket = map.get(r.getCardId());
            if (bucket == null) {
                bucket = new ArrayList<String>();
                map.put(r.getCardId(), bucket);
            }
            bucket.add(name);
        }
        return map;
    }

    private Map<Long, String> loadChapterPathMap(Set<Long> chapterIds) {
        Map<Long, String> map = new HashMap<Long, String>();
        if (chapterIds.isEmpty()) {
            return map;
        }
        List<BizChapter> chapters = chapterMapper.selectBatchIds(chapterIds);
        for (BizChapter c : chapters) {
            map.put(c.getChapterId(), c.getChapterName());
        }
        return map;
    }
}
