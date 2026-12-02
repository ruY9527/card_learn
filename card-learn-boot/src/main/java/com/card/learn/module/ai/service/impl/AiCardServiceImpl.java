package com.card.learn.module.ai.service.impl;

import com.card.learn.common.constant.AppMessages;
import com.card.learn.module.ai.model.dto.AiCardDTO;
import com.card.learn.module.content.model.entity.BizCard;
import com.card.learn.module.content.model.entity.BizCardTag;
import com.card.learn.module.content.model.entity.BizTag;
import com.card.learn.module.ai.service.AiCardService;
import com.card.learn.module.content.service.IBizCardService;
import com.card.learn.module.content.service.IBizCardTagService;
import com.card.learn.module.content.service.IBizTagService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * AI 卡片服务实现
 */
@Service
@RequiredArgsConstructor
public class AiCardServiceImpl implements AiCardService {

    private static final int MAX_PARAGRAPHS = 5;
    private static final int FRONT_PREVIEW_LENGTH = 20;
    private static final int DEFAULT_DIFFICULTY = 3;

    private final IBizCardService cardService;
    private final IBizTagService tagService;
    private final IBizCardTagService cardTagService;

    @Override
    public List<AiCardDTO> convertText(String content) {
        List<AiCardDTO> result = new ArrayList<>();
        if (content == null || content.trim().isEmpty()) {
            return result;
        }

        String[] paragraphs = content.split("\n\n");
        for (int i = 0; i < paragraphs.length && i < MAX_PARAGRAPHS; i++) {
            String paragraph = paragraphs[i].trim();
            if (paragraph.isEmpty()) {
                continue;
            }
            AiCardDTO card = new AiCardDTO();
            if (paragraph.contains("?") || paragraph.contains("？")) {
                String[] parts = paragraph.split("[?？]");
                card.setFrontContent(parts[0] + "?");
                card.setBackContent(parts.length > 1 ? parts[1].trim() : AppMessages.AI_REFER_TEXTBOOK);
            } else {
                card.setFrontContent("什么是"
                        + paragraph.substring(0, Math.min(FRONT_PREVIEW_LENGTH, paragraph.length())) + "?");
                card.setBackContent(paragraph);
            }
            card.setDifficultyLevel(DEFAULT_DIFFICULTY);
            card.setTags(Arrays.asList(AppMessages.AI_GENERATED));
            result.add(card);
        }
        return result;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void batchSaveCards(Long subjectId, List<AiCardDTO> cards) {
        if (cards == null || cards.isEmpty()) {
            return;
        }

        Map<String, Long> tagIdMap = resolveTagIds(cards);

        for (AiCardDTO cardDto : cards) {
            BizCard card = new BizCard();
            card.setSubjectId(subjectId);
            card.setFrontContent(cardDto.getFrontContent());
            card.setBackContent(cardDto.getBackContent());
            card.setDifficultyLevel(cardDto.getDifficultyLevel());
            cardService.save(card);

            if (cardDto.getTags() == null) {
                continue;
            }
            for (String tagName : cardDto.getTags()) {
                Long tagId = tagIdMap.get(tagName);
                if (tagId == null) {
                    continue;
                }
                BizCardTag cardTag = new BizCardTag();
                cardTag.setCardId(card.getCardId());
                cardTag.setTagId(tagId);
                cardTagService.save(cardTag);
            }
        }
    }

    /**
     * 批量查询/创建标签，返回标签名到标签ID的映射，避免逐卡逐标签查询
     */
    private Map<String, Long> resolveTagIds(List<AiCardDTO> cards) {
        Set<String> tagNames = new LinkedHashSet<>();
        for (AiCardDTO card : cards) {
            if (card.getTags() != null) {
                tagNames.addAll(card.getTags());
            }
        }

        Map<String, Long> tagIdMap = new HashMap<>();
        if (tagNames.isEmpty()) {
            return tagIdMap;
        }

        List<BizTag> existing = tagService.lambdaQuery()
                .in(BizTag::getTagName, tagNames)
                .list();
        existing.forEach(tag -> tagIdMap.put(tag.getTagName(), tag.getTagId()));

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
}
