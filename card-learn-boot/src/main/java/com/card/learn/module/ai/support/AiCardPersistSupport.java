package com.card.learn.module.ai.support;

import com.card.learn.module.ai.model.dto.AiCardDTO;
import com.card.learn.module.content.model.entity.BizCard;
import com.card.learn.module.content.model.entity.BizCardDraft;
import com.card.learn.module.content.model.entity.BizCardTag;
import com.card.learn.module.content.model.entity.BizTag;
import com.card.learn.module.content.service.IBizCardDraftService;
import com.card.learn.module.content.service.IBizCardResourceService;
import com.card.learn.module.content.service.IBizCardService;
import com.card.learn.module.content.service.IBizCardTagService;
import com.card.learn.module.content.service.IBizTagService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * AI 卡片批量落库与标签解析辅助组件（v4.2 从 AiCardServiceImpl 解压）
 */
@Component
@RequiredArgsConstructor
public class AiCardPersistSupport {

    private final IBizCardService cardService;
    private final IBizTagService tagService;
    private final IBizCardTagService cardTagService;
    private final IBizCardDraftService draftService;
    private final IBizCardResourceService cardResourceService;

    /**
     * 批量保存为已发布卡片并写入标签关联
     */
    public void savePublishedCards(Long subjectId, List<AiCardDTO> cards, Map<String, Long> tagIdMap) {
        for (AiCardDTO cardDto : cards) {
            BizCard card = new BizCard();
            card.setSubjectId(subjectId);
            card.setFrontContent(cardDto.getFrontContent());
            card.setBackContent(cardDto.getBackContent());
            card.setDifficultyLevel(cardDto.getDifficultyLevel());
            cardService.save(card);
            saveCardTags(card.getCardId(), cardDto.getTags(), tagIdMap);
            if (cardDto.getResources() != null && !cardDto.getResources().isEmpty()) {
                cardResourceService.attachResourcesBatch(card.getCardId(), cardDto.getResources(), card.getCreateBy());
            }
        }
    }

    /**
     * 批量保存为待审核草稿
     */
    public void saveDraftCards(Long subjectId, Long createBy, List<AiCardDTO> cards, Map<String, Long> tagIdMap) {
        for (AiCardDTO cardDto : cards) {
            BizCardDraft draft = new BizCardDraft();
            draft.setSubjectId(subjectId);
            draft.setFrontContent(cardDto.getFrontContent());
            draft.setBackContent(cardDto.getBackContent());
            draft.setDifficultyLevel(cardDto.getDifficultyLevel());
            draft.setCreateBy(createBy);
            draft.setAuditStatus("0");
            draft.setTagIds(buildTagIdsJson(cardDto.getTags(), tagIdMap));
            draft.setCreateTime(LocalDateTime.now());
            draftService.save(draft);
        }
    }

    /**
     * 批量查询/创建标签，返回标签名到标签ID的映射，避免逐卡逐标签查询
     */
    public Map<String, Long> resolveTagIds(List<AiCardDTO> cards) {
        Set<String> tagNames = new LinkedHashSet<String>();
        for (AiCardDTO card : cards) {
            if (card.getTags() != null) {
                tagNames.addAll(card.getTags());
            }
        }
        Map<String, Long> tagIdMap = new HashMap<String, Long>();
        if (tagNames.isEmpty()) {
            return tagIdMap;
        }
        List<BizTag> existing = tagService.lambdaQuery()
                .in(BizTag::getTagName, tagNames)
                .list();
        for (BizTag tag : existing) {
            tagIdMap.put(tag.getTagName(), tag.getTagId());
        }
        for (String tagName : tagNames) {
            if (tagIdMap.containsKey(tagName)) {
                continue;
            }
            BizTag tag = new BizTag();
            tag.setTagName(tagName);
            tagService.save(tag);
            tagIdMap.put(tagName, tag.getTagId());
        }
        return tagIdMap;
    }

    private void saveCardTags(Long cardId, List<String> tags, Map<String, Long> tagIdMap) {
        if (tags == null) {
            return;
        }
        for (String tagName : tags) {
            Long tagId = tagIdMap.get(tagName);
            if (tagId == null) {
                continue;
            }
            BizCardTag cardTag = new BizCardTag();
            cardTag.setCardId(cardId);
            cardTag.setTagId(tagId);
            cardTagService.save(cardTag);
        }
    }

    private String buildTagIdsJson(List<String> tags, Map<String, Long> tagIdMap) {
        if (tags == null || tags.isEmpty()) {
            return null;
        }
        StringBuilder builder = new StringBuilder("[");
        boolean first = true;
        for (String tagName : tags) {
            Long tagId = tagIdMap.get(tagName);
            if (tagId == null) {
                continue;
            }
            if (!first) {
                builder.append(',');
            }
            builder.append(tagId);
            first = false;
        }
        if (first) {
            return null;
        }
        builder.append(']');
        return builder.toString();
    }
}
