package com.card.learn.module.content.transfer;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.card.learn.common.constant.AppConstants;
import com.card.learn.common.constant.CardType;
import com.card.learn.common.constant.DuplicateStrategy;
import com.card.learn.module.content.mapper.BizChapterMapper;
import com.card.learn.module.content.model.entity.BizCard;
import com.card.learn.module.content.model.entity.BizCardDraft;
import com.card.learn.module.content.model.entity.BizCardTag;
import com.card.learn.module.content.model.entity.BizChapter;
import com.card.learn.module.content.model.entity.BizTag;
import com.card.learn.module.content.model.vo.ImportCardItem;
import com.card.learn.module.content.model.vo.ImportSummaryVO;
import com.card.learn.module.content.service.IBizCardDraftService;
import com.card.learn.module.content.service.IBizCardResourceService;
import com.card.learn.module.content.service.IBizCardService;
import com.card.learn.module.content.service.IBizCardTagService;
import com.card.learn.module.content.service.IBizTagService;
import com.card.learn.module.content.util.ClozeSyntaxUtil;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 批量卡片入库公共支撑组件（v1.7）
 * <p>同时服务 Phase 2（流水线分档提交）与 Phase 3（多格式导入）：
 * - 规范化正面标题 SHA-256 指纹去重（SKIP / UPDATE）；
 * - 按 chapterPath 自动在 biz_chapter 建树并绑定 chapter_id；
 * - 批量解析/创建标签；
 * - 支持 PUBLISHED（直接发布）与 AUDIT（进入 biz_card_draft 审批流）。</p>
 */
@Component
@RequiredArgsConstructor
public class CardBatchImportSupport {

    private static final int DEFAULT_DIFFICULTY = 3;

    private final IBizCardService cardService;
    private final IBizCardDraftService draftService;
    private final IBizCardResourceService cardResourceService;
    private final IBizTagService tagService;
    private final IBizCardTagService cardTagService;
    private final BizChapterMapper chapterMapper;
    private final ObjectMapper objectMapper;

    /**
     * 规范化卡片正面标题用于同科目去重
     */
    public static String normalizeFront(String front) {
        if (front == null) {
            return "";
        }
        return front.trim()
                .replace('？', '?')
                .replaceAll("\\s+", " ")
                .toLowerCase();
    }

    /**
     * 计算规范化正面标题的 SHA-256 十六进制指纹
     */
    public static String fingerprintFront(String front) {
        String normalized = normalizeFront(front);
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] digest = md.digest(normalized.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder(digest.length * 2);
            for (byte b : digest) {
                String hex = Integer.toHexString(b & 0xff);
                if (hex.length() == 1) {
                    sb.append('0');
                }
                sb.append(hex);
            }
            return sb.toString();
        } catch (Exception e) {
            return normalized;
        }
    }

    /**
     * 加载指定科目下存量卡片的「指纹 -> 卡片ID」映射
     */
    public Map<String, Long> loadExistingFingerprints(Long subjectId) {
        Map<String, Long> map = new HashMap<String, Long>();
        if (subjectId == null) {
            return map;
        }
        List<BizCard> existing = cardService.lambdaQuery()
                .select(BizCard::getCardId, BizCard::getFrontContent)
                .eq(BizCard::getSubjectId, subjectId)
                .list();
        for (BizCard card : existing) {
            String fp = fingerprintFront(card.getFrontContent());
            if (!map.containsKey(fp)) {
                map.put(fp, card.getCardId());
            }
        }
        return map;
    }

    /**
     * 为预览列表标记重复状态（不写库）
     */
    public int markDuplicates(Long subjectId, List<ImportCardItem> items) {
        Map<String, Long> existingMap = loadExistingFingerprints(subjectId);
        Set<String> seenInBatch = new LinkedHashSet<String>();
        int dupCount = 0;
        for (ImportCardItem item : items) {
            String fp = fingerprintFront(item.getFrontContent());
            Long existingId = existingMap.get(fp);
            if (existingId != null || !seenInBatch.add(fp)) {
                item.setDuplicate(Boolean.TRUE);
                item.setExistingCardId(existingId);
                dupCount++;
            } else {
                item.setDuplicate(Boolean.FALSE);
                item.setExistingCardId(null);
            }
        }
        return dupCount;
    }

    /**
     * 批量导入/提交卡片
     */
    @Transactional(rollbackFor = Exception.class)
    public ImportSummaryVO commitBatch(Long subjectId,
                                       List<ImportCardItem> items,
                                       String target,
                                       DuplicateStrategy duplicateStrategy,
                                       boolean autoCreateChapter,
                                       Long operatorId) {
        ImportSummaryVO summary = new ImportSummaryVO();
        if (items == null || items.isEmpty()) {
            return summary;
        }
        summary.setTotal(items.size());

        boolean toAudit = "AUDIT".equalsIgnoreCase(target);
        DuplicateStrategy strategy = duplicateStrategy == null ? DuplicateStrategy.SKIP : duplicateStrategy;
        Map<String, Long> existingMap = loadExistingFingerprints(subjectId);
        Map<String, Long> tagIdMap = resolveTagIds(items, summary);
        Map<String, Long> chapterCache = loadChapterCache(subjectId);

        for (int i = 0; i < items.size(); i++) {
            ImportCardItem item = items.get(i);
            String front = item.getFrontContent() == null ? "" : item.getFrontContent().trim();
            String back = item.getBackContent() == null ? "" : item.getBackContent().trim();
            if (front.isEmpty() || back.isEmpty()) {
                summary.setFailed(summary.getFailed() + 1);
                summary.getErrors().add("第 " + (i + 1) + " 条正面或反面为空");
                continue;
            }

            String cardType = normalizeCardType(item.getCardType(), front);
            if (CardType.CLOZE.getCode().equals(cardType)) {
                try {
                    ClozeSyntaxUtil.validateClozeContent(front, cardType);
                } catch (Exception e) {
                    summary.setFailed(summary.getFailed() + 1);
                    summary.getErrors().add("第 " + (i + 1) + " 条挖空语法无效: " + e.getMessage());
                    continue;
                }
            }

            int difficulty = clampDifficulty(item.getDifficultyLevel());
            Long chapterId = autoCreateChapter
                    ? resolveOrCreateChapter(subjectId, item.getChapterPath(), chapterCache, summary, operatorId)
                    : null;

            String fp = fingerprintFront(front);
            Long existingCardId = existingMap.get(fp);

            if (toAudit) {
                if (existingCardId != null && strategy == DuplicateStrategy.SKIP) {
                    summary.setSkipped(summary.getSkipped() + 1);
                    continue;
                }
                saveDraft(subjectId, chapterId, cardType, front, back, difficulty, item.getTags(), tagIdMap, operatorId);
                summary.setDrafted(summary.getDrafted() + 1);
                continue;
            }

            if (existingCardId != null) {
                if (strategy == DuplicateStrategy.SKIP) {
                    summary.setSkipped(summary.getSkipped() + 1);
                    continue;
                }
                updateExistingCard(existingCardId, chapterId, cardType, back, difficulty, item.getTags(), tagIdMap);
                if (item.getResources() != null && !item.getResources().isEmpty()) {
                    cardResourceService.attachResourcesBatch(existingCardId, item.getResources(), operatorId);
                }
                summary.setUpdated(summary.getUpdated() + 1);
            } else {
                Long newCardId = insertNewCard(subjectId, chapterId, cardType, front, back, difficulty,
                        item.getTags(), tagIdMap, operatorId);
                if (item.getResources() != null && !item.getResources().isEmpty()) {
                    cardResourceService.attachResourcesBatch(newCardId, item.getResources(), operatorId);
                }
                existingMap.put(fp, newCardId);
                summary.setInserted(summary.getInserted() + 1);
            }
        }
        return summary;
    }

    private String normalizeCardType(String rawType, String front) {
        if (rawType != null && CardType.CLOZE.getCode().equalsIgnoreCase(rawType.trim())) {
            return CardType.CLOZE.getCode();
        }
        if ((rawType == null || rawType.trim().isEmpty()) && ClozeSyntaxUtil.countBlanks(front) > 0) {
            return CardType.CLOZE.getCode();
        }
        return CardType.QA.getCode();
    }

    private int clampDifficulty(Integer level) {
        if (level == null) {
            return DEFAULT_DIFFICULTY;
        }
        return Math.max(1, Math.min(5, level));
    }

    private Long insertNewCard(Long subjectId, Long chapterId, String cardType,
                               String front, String back, int difficulty,
                               List<String> tags, Map<String, Long> tagIdMap, Long operatorId) {
        BizCard card = new BizCard();
        card.setSubjectId(subjectId);
        card.setChapterId(chapterId);
        card.setCardType(cardType);
        card.setFrontContent(front);
        card.setBackContent(back);
        card.setDifficultyLevel(difficulty);
        card.setAuditStatus(AppConstants.AUDIT_APPROVED);
        card.setCreateBy(operatorId);
        cardService.save(card);
        bindCardTags(card.getCardId(), tags, tagIdMap);
        return card.getCardId();
    }

    private void updateExistingCard(Long cardId, Long chapterId, String cardType,
                                    String back, int difficulty,
                                    List<String> tags, Map<String, Long> tagIdMap) {
        BizCard update = new BizCard();
        update.setCardId(cardId);
        update.setBackContent(back);
        update.setCardType(cardType);
        update.setDifficultyLevel(difficulty);
        if (chapterId != null) {
            update.setChapterId(chapterId);
        }
        cardService.updateById(update);
        if (tags != null && !tags.isEmpty()) {
            cardTagService.lambdaUpdate().eq(BizCardTag::getCardId, cardId).remove();
            bindCardTags(cardId, tags, tagIdMap);
        }
    }

    private void saveDraft(Long subjectId, Long chapterId, String cardType,
                           String front, String back, int difficulty,
                           List<String> tags, Map<String, Long> tagIdMap, Long operatorId) {
        BizCardDraft draft = new BizCardDraft();
        draft.setSubjectId(subjectId);
        draft.setChapterId(chapterId);
        draft.setCardType(cardType);
        draft.setFrontContent(front);
        draft.setBackContent(back);
        draft.setDifficultyLevel(difficulty);
        draft.setAuditStatus(AppConstants.AUDIT_PENDING);
        draft.setCreateBy(operatorId);
        List<Long> tagIds = new ArrayList<Long>();
        if (tags != null) {
            for (String name : tags) {
                Long id = tagIdMap.get(name == null ? "" : name.trim());
                if (id != null && !tagIds.contains(id)) {
                    tagIds.add(id);
                }
            }
        }
        try {
            draft.setTagIds(objectMapper.writeValueAsString(tagIds));
        } catch (Exception e) {
            draft.setTagIds("[]");
        }
        draftService.save(draft);
    }

    private void bindCardTags(Long cardId, List<String> tags, Map<String, Long> tagIdMap) {
        if (tags == null || tags.isEmpty()) {
            return;
        }
        Set<Long> bound = new LinkedHashSet<Long>();
        for (String rawName : tags) {
            if (rawName == null || rawName.trim().isEmpty()) {
                continue;
            }
            Long tagId = tagIdMap.get(rawName.trim());
            if (tagId != null && bound.add(tagId)) {
                BizCardTag rel = new BizCardTag();
                rel.setCardId(cardId);
                rel.setTagId(tagId);
                cardTagService.save(rel);
            }
        }
    }

    private Map<String, Long> resolveTagIds(List<ImportCardItem> items, ImportSummaryVO summary) {
        Set<String> names = new LinkedHashSet<String>();
        for (ImportCardItem item : items) {
            if (item.getTags() != null) {
                for (String t : item.getTags()) {
                    if (t != null && !t.trim().isEmpty()) {
                        names.add(t.trim());
                    }
                }
            }
        }
        Map<String, Long> result = new HashMap<String, Long>();
        if (names.isEmpty()) {
            return result;
        }
        List<BizTag> existing = tagService.lambdaQuery().in(BizTag::getTagName, names).list();
        for (BizTag tag : existing) {
            result.put(tag.getTagName(), tag.getTagId());
        }
        for (String name : names) {
            if (!result.containsKey(name)) {
                BizTag newTag = new BizTag();
                newTag.setTagName(name);
                tagService.save(newTag);
                result.put(name, newTag.getTagId());
                summary.setTagsCreated(summary.getTagsCreated() + 1);
            }
        }
        return result;
    }

    private Map<String, Long> loadChapterCache(Long subjectId) {
        Map<String, Long> cache = new HashMap<String, Long>();
        List<BizChapter> chapters = chapterMapper.selectList(
                new LambdaQueryWrapper<BizChapter>().eq(BizChapter::getSubjectId, subjectId));
        if (chapters != null) {
            for (BizChapter c : chapters) {
                long pid = c.getParentId() == null ? 0L : c.getParentId();
                cache.put(pid + "::" + c.getChapterName().trim(), c.getChapterId());
            }
        }
        return cache;
    }

    private Long resolveOrCreateChapter(Long subjectId, String chapterPath,
                                        Map<String, Long> cache, ImportSummaryVO summary, Long operatorId) {
        if (chapterPath == null || chapterPath.trim().isEmpty()) {
            return null;
        }
        String[] parts = chapterPath.split("[>/\\\\]");
        long parentId = 0L;
        Long lastChapterId = null;
        for (String raw : parts) {
            String name = raw.trim();
            if (name.isEmpty()) {
                continue;
            }
            if (name.length() > 120) {
                name = name.substring(0, 120);
            }
            String key = parentId + "::" + name;
            Long chapterId = cache.get(key);
            if (chapterId == null) {
                BizChapter chapter = new BizChapter();
                chapter.setSubjectId(subjectId);
                chapter.setParentId(parentId);
                chapter.setChapterName(name);
                chapter.setOrderNum(0);
                chapter.setDelFlag("0");
                chapter.setCreateBy(operatorId);
                chapterMapper.insert(chapter);
                chapterId = chapter.getChapterId();
                cache.put(key, chapterId);
                summary.setChaptersCreated(summary.getChaptersCreated() + 1);
            }
            parentId = chapterId;
            lastChapterId = chapterId;
        }
        return lastChapterId;
    }
}
