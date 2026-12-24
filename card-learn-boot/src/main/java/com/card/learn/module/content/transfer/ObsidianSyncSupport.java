package com.card.learn.module.content.transfer;

import com.card.learn.common.constant.AppConstants;
import com.card.learn.common.exception.BusinessException;
import com.card.learn.common.util.Preconditions;
import com.card.learn.module.ai.support.ContentHashUtil;
import com.card.learn.module.content.mapper.BizCardDraftMapper;
import com.card.learn.module.content.mapper.BizCardMapper;
import com.card.learn.module.content.mapper.BizCardTagMapper;
import com.card.learn.module.content.mapper.BizChapterMapper;
import com.card.learn.module.content.mapper.BizTagMapper;
import com.card.learn.module.content.model.dto.ObsidianSyncDTO;
import com.card.learn.module.content.model.entity.BizCard;
import com.card.learn.module.content.model.entity.BizCardDraft;
import com.card.learn.module.content.model.entity.BizCardTag;
import com.card.learn.module.content.model.entity.BizChapter;
import com.card.learn.module.content.model.entity.BizTag;
import com.card.learn.module.content.model.vo.ObsidianSyncVO;
import com.card.learn.module.content.service.IBizCardService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Obsidian 增量同步业务支撑组件（v3.4）
 * <p>
 * 身份统一来自 SecurityUtils；普通用户仅可写入自身待审草稿，管理员可直接更新主库卡片，
 * 严防越权篡改公共卡片。dryRun 默认 true，仅预演差异不落库。
 */
@Component
@RequiredArgsConstructor
public class ObsidianSyncSupport {

    private static final int MAX_EXPORT_CARDS = 500;
    private static final int MAX_SYNC_BYTES = 2 * 1024 * 1024;
    private static final int MAX_SYNC_DOCS = 300;

    private final IBizCardService cardService;
    private final BizCardMapper cardMapper;
    private final BizCardDraftMapper cardDraftMapper;
    private final BizCardTagMapper cardTagMapper;
    private final BizChapterMapper chapterMapper;
    private final BizTagMapper tagMapper;

    /** 导出带标准 YAML Frontmatter 的 Obsidian Markdown 讲义 */
    public String exportMarkdown(Long subjectId, Long userId) {
        Preconditions.requireUser(userId);
        List<BizCard> cards = cardService.lambdaQuery()
                .select(BizCard::getCardId, BizCard::getSubjectId, BizCard::getChapterId,
                        BizCard::getCardType, BizCard::getFrontContent, BizCard::getBackContent)
                .eq(BizCard::getAuditStatus, AppConstants.AUDIT_APPROVED)
                .eq(subjectId != null, BizCard::getSubjectId, subjectId)
                .orderByAsc(BizCard::getCardId)
                .last("LIMIT " + MAX_EXPORT_CARDS)
                .list();

        List<Long> cardIds = new ArrayList<Long>();
        for (BizCard c : cards) {
            cardIds.add(c.getCardId());
        }
        Map<Long, List<String>> tagNamesMap = loadTagNames(cardIds);

        List<ObsidianMarkdownCodec.SourceCard> sources = new ArrayList<ObsidianMarkdownCodec.SourceCard>();
        for (BizCard c : cards) {
            ObsidianMarkdownCodec.SourceCard source = new ObsidianMarkdownCodec.SourceCard();
            source.setCardId(c.getCardId());
            source.setSubjectId(c.getSubjectId());
            source.setChapter(resolveChapter(c.getChapterId()));
            source.setCardType(c.getCardType() == null ? "QA" : c.getCardType());
            source.setTags(tagNamesMap.containsKey(c.getCardId())
                    ? tagNamesMap.get(c.getCardId()) : new ArrayList<String>());
            source.setFrontContent(c.getFrontContent());
            source.setBackContent(c.getBackContent());
            sources.add(source);
        }
        return ObsidianMarkdownCodec.exportMarkdown(sources);
    }

    /**
     * 增量预演或应用差异；dryRun 为 null 时按 true 处理（安全默认）
     */
    @Transactional(rollbackFor = Exception.class)
    public ObsidianSyncVO sync(ObsidianSyncDTO dto, Long userId, boolean admin) {
        Preconditions.requireUser(userId);
        if (dto == null) {
            throw new BusinessException("请求体不能为空");
        }
        String markdown = Preconditions.requireNotBlank(dto.getMarkdownText(), "请提供 Obsidian Markdown 内容");
        if (markdown.getBytes(java.nio.charset.StandardCharsets.UTF_8).length > MAX_SYNC_BYTES) {
            throw new BusinessException("Markdown 内容超过 2MB 上限");
        }
        boolean dryRun = dto.getDryRun() == null || dto.getDryRun();

        List<ObsidianMarkdownCodec.ObsidianDocument> docs = ObsidianMarkdownCodec.parse(markdown);
        if (docs.size() > MAX_SYNC_DOCS) {
            throw new BusinessException("单次同步最多支持 " + MAX_SYNC_DOCS + " 张卡片");
        }
        List<BizCard> approved = cardService.lambdaQuery()
                .select(BizCard::getCardId, BizCard::getFrontContent, BizCard::getBackContent)
                .eq(BizCard::getAuditStatus, AppConstants.AUDIT_APPROVED)
                .list();
        Map<Long, String> existingHashMap = new HashMap<Long, String>();
        for (BizCard c : approved) {
            existingHashMap.put(c.getCardId(), ContentHashUtil.hashCard(c.getFrontContent(), c.getBackContent()));
        }

        List<ObsidianMarkdownCodec.Classification> classifications =
                ObsidianMarkdownCodec.classify(docs, existingHashMap);
        ObsidianSyncVO vo = new ObsidianSyncVO();
        vo.setDryRun(dryRun);
        int create = 0, update = 0, unchanged = 0, invalid = 0, applied = 0;

        for (ObsidianMarkdownCodec.Classification item : classifications) {
            String action = item.getAction();
            ObsidianMarkdownCodec.ObsidianDocument doc = item.getDocument();
            vo.getItems().add(toItemVO(doc, action, item.getReason()));
            if (ObsidianMarkdownCodec.ACTION_CREATE.equals(action)) {
                create++;
            } else if (ObsidianMarkdownCodec.ACTION_UPDATE.equals(action)) {
                update++;
            } else if (ObsidianMarkdownCodec.ACTION_UNCHANGED.equals(action)) {
                unchanged++;
            } else {
                invalid++;
            }
            if (!dryRun && (ObsidianMarkdownCodec.ACTION_CREATE.equals(action)
                    || ObsidianMarkdownCodec.ACTION_UPDATE.equals(action))) {
                if (admin) {
                    applyToMaster(doc, action, userId);
                } else {
                    applyToOwnDraft(doc, userId);
                }
                applied++;
            }
        }
        vo.setCreateCount(create);
        vo.setUpdateCount(update);
        vo.setUnchangedCount(unchanged);
        vo.setInvalidCount(invalid);
        vo.setAppliedCount(applied);
        return vo;
    }

    /** 管理员：CREATE 新增主库卡片，UPDATE 更新主库已通过卡片 */
    private void applyToMaster(ObsidianMarkdownCodec.ObsidianDocument doc, String action, Long adminId) {
        BizCard card;
        if (ObsidianMarkdownCodec.ACTION_CREATE.equals(action)) {
            card = new BizCard();
            card.setSubjectId(doc.getSubjectId());
            card.setCardType(doc.getCardType() == null ? "QA" : doc.getCardType());
            card.setAuditStatus(AppConstants.AUDIT_APPROVED);
            card.setFrontContent(doc.getFrontContent());
            card.setBackContent(doc.getBackContent());
            card.setCreateBy(adminId);
            card.setUpdateBy(adminId);
            cardMapper.insert(card);
        } else {
            card = cardMapper.selectById(doc.getCardId());
            if (card == null || !AppConstants.AUDIT_APPROVED.equals(card.getAuditStatus())) {
                throw new BusinessException("卡片不存在或状态不可更新: " + doc.getCardId());
            }
            card.setFrontContent(doc.getFrontContent());
            card.setBackContent(doc.getBackContent());
            card.setUpdateBy(adminId);
            cardMapper.updateById(card);
        }
    }

    /** 普通用户：一律写入自身待审草稿，绝不触碰主库公共卡片 */
    private void applyToOwnDraft(ObsidianMarkdownCodec.ObsidianDocument doc, Long userId) {
        BizCardDraft draft = new BizCardDraft();
        draft.setSubjectId(doc.getSubjectId());
        draft.setCardType(doc.getCardType() == null ? "QA" : doc.getCardType());
        draft.setFrontContent(doc.getFrontContent());
        draft.setBackContent(doc.getBackContent());
        draft.setAuditStatus(AppConstants.AUDIT_PENDING);
        draft.setCreateBy(userId);
        draft.setUpdateBy(userId);
        cardDraftMapper.insert(draft);
    }

    private ObsidianSyncVO.Item toItemVO(ObsidianMarkdownCodec.ObsidianDocument doc, String action, String reason) {
        ObsidianSyncVO.Item vo = new ObsidianSyncVO.Item();
        if (doc != null) {
            vo.setCardId(doc.getCardId());
            vo.setSubjectId(doc.getSubjectId());
            vo.setChapter(doc.getChapter());
            vo.setCardType(doc.getCardType());
            vo.setTags(doc.getTags() == null ? new ArrayList<String>() : doc.getTags());
            vo.setContentHash(doc.getContentHash());
        }
        vo.setAction(action);
        vo.setReason(reason);
        return vo;
    }

    private Map<Long, List<String>> loadTagNames(List<Long> cardIds) {
        Map<Long, List<String>> result = new HashMap<Long, List<String>>();
        if (cardIds.isEmpty()) {
            return result;
        }
        List<BizCardTag> rels = cardTagMapper.selectList(
                new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<BizCardTag>()
                        .in(BizCardTag::getCardId, cardIds));
        List<Long> tagIds = new ArrayList<Long>();
        for (BizCardTag rel : rels) {
            if (rel.getTagId() != null) {
                tagIds.add(rel.getTagId());
            }
        }
        Map<Long, String> tagNameMap = new HashMap<Long, String>();
        if (!tagIds.isEmpty()) {
            List<BizTag> tags = tagMapper.selectList(
                    new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<BizTag>()
                            .in(BizTag::getTagId, tagIds));
            for (BizTag tag : tags) {
                if (tag.getTagId() != null && tag.getTagName() != null) {
                    tagNameMap.put(tag.getTagId(), tag.getTagName());
                }
            }
        }
        for (BizCardTag rel : rels) {
            String name = tagNameMap.get(rel.getTagId());
            if (name == null) {
                continue;
            }
            List<String> bucket = result.get(rel.getCardId());
            if (bucket == null) {
                bucket = new ArrayList<String>();
                result.put(rel.getCardId(), bucket);
            }
            bucket.add(name);
        }
        return result;
    }

    private String resolveChapter(Long chapterId) {
        if (chapterId == null) {
            return "";
        }
        BizChapter chapter = chapterMapper.selectById(chapterId);
        return chapter == null || chapter.getChapterName() == null ? "" : chapter.getChapterName();
    }
}
