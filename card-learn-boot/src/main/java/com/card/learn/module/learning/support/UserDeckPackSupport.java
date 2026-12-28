package com.card.learn.module.learning.support;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.card.learn.common.constant.AppMessages;
import com.card.learn.common.constant.CardAuditStatus;
import com.card.learn.common.exception.BusinessException;
import com.card.learn.module.content.model.entity.BizCard;
import com.card.learn.module.content.model.vo.ImportCardItem;
import com.card.learn.module.content.service.IBizCardService;
import com.card.learn.module.learning.mapper.BizUserDeckCardMapper;
import com.card.learn.module.learning.mapper.BizUserDeckMapper;
import com.card.learn.module.learning.model.entity.BizUserDeck;
import com.card.learn.module.learning.model.entity.BizUserDeckCard;
import com.card.learn.module.learning.model.vo.DeckCardVO;
import com.card.learn.module.learning.model.vo.DeckImportTextResultVO;
import com.card.learn.module.learning.model.vo.UserDeckVO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.util.CollectionUtils;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * 用户卡组一键打包共享组件（v4.0）：
 * 统一承载 limit 钳位、卡片 ID 去重、空列表拦截、卡组额度校验、私密卡组落库与关联卡片写入。
 * 供错题本打包（v3.9）与收藏夹打包（v4.0）复用。
 */
@Component
@RequiredArgsConstructor
public class UserDeckPackSupport {

    public static final int MAX_DECKS_PER_USER = 30;

    public static final int MAX_CARDS_PER_DECK = 500;

    private final BizUserDeckMapper deckMapper;

    private final BizUserDeckCardMapper deckCardMapper;

    private final IBizCardService cardService;

    /**
     * 将候选卡片打包为默认私密卡组（isPublic = 0）。
     */
    public UserDeckVO pack(Long userId, List<Long> candidateIds, Integer rawLimit,
                           String defaultDeckName, String descriptionPrefix,
                           String emptyMessage, String requestedName) {
        checkDeckLimit(userId);
        int maxCards = clampLimit(rawLimit);
        List<Long> uniqueIds = distinctIds(candidateIds);
        if (uniqueIds.isEmpty()) {
            throw new BusinessException(emptyMessage);
        }
        if (uniqueIds.size() > maxCards) {
            uniqueIds = uniqueIds.subList(0, maxCards);
        }

        String deckName = (requestedName != null && !requestedName.trim().isEmpty())
                ? abbreviate(requestedName.trim(), 50) : defaultDeckName;
        BizUserDeck deck = new BizUserDeck();
        deck.setUserId(userId);
        deck.setDeckName(deckName);
        deck.setDescription(descriptionPrefix + uniqueIds.size() + " 张");
        deck.setCoverTheme("indigo");
        deck.setIsPublic(0);
        deck.setCloneCount(0);
        deck.setDelFlag("0");
        deckMapper.insert(deck);

        int sort = 0;
        for (Long cardId : uniqueIds) {
            BizUserDeckCard rel = new BizUserDeckCard();
            rel.setDeckId(deck.getDeckId());
            rel.setCardId(cardId);
            rel.setSortOrder(sort++);
            deckCardMapper.insert(rel);
        }
        return toVO(deck, sort);
    }

    /** 向已有卡组追加已审核且尚未关联的卡片 */
    public int appendApprovedCards(Long deckId, List<Long> requestedIds) {
        List<BizCard> cards = cardService.listByIds(requestedIds);
        Set<Long> approvedIds = new HashSet<Long>();
        for (BizCard card : cards) {
            if (card != null && (card.getAuditStatus() == null
                    || CardAuditStatus.isApproved(card.getAuditStatus()))) {
                approvedIds.add(card.getCardId());
            }
        }
        List<BizUserDeckCard> linked = deckCardMapper.selectList(Wrappers.<BizUserDeckCard>lambdaQuery()
                .eq(BizUserDeckCard::getDeckId, deckId)
                .in(BizUserDeckCard::getCardId, requestedIds));
        for (BizUserDeckCard row : linked) {
            approvedIds.remove(row.getCardId());
        }
        int order = deckCardMapper.maxSortOrder(deckId);
        int added = 0;
        for (BizCard card : cards) {
            if (card == null || !approvedIds.contains(card.getCardId())) {
                continue;
            }
            BizUserDeckCard link = new BizUserDeckCard();
            link.setDeckId(deckId);
            link.setCardId(card.getCardId());
            link.setSortOrder(++order);
            deckCardMapper.insert(link);
            added++;
        }
        return added;
    }

    /** 克隆公开卡组时仅复制已审核卡片 */
    public int copyApprovedCards(Long sourceDeckId, Long sourceUserId, Long targetDeckId) {
        List<DeckCardVO> sourceCards = deckCardMapper.selectDeckCards(sourceDeckId, sourceUserId, null);
        List<Long> cardIds = new ArrayList<Long>();
        for (DeckCardVO item : sourceCards) {
            cardIds.add(item.getCardId());
        }
        if (cardIds.isEmpty()) {
            return 0;
        }
        List<BizCard> cards = cardService.listByIds(cardIds);
        int order = 0;
        for (BizCard card : cards) {
            if (card == null || !CardAuditStatus.isApproved(card.getAuditStatus())) {
                continue;
            }
            BizUserDeckCard link = new BizUserDeckCard();
            link.setDeckId(targetDeckId);
            link.setCardId(card.getCardId());
            link.setSortOrder(++order);
            deckCardMapper.insert(link);
            if (order >= MAX_CARDS_PER_DECK) {
                break;
            }
        }
        return order;
    }

    /** 将 limit 钳位到 [1, 500]，缺省为 100 */
    public int clampLimit(Integer rawLimit) {
        int value = rawLimit == null ? 100 : rawLimit.intValue();
        return Math.max(1, Math.min(MAX_CARDS_PER_DECK, value));
    }

    /** 校验用户卡组数量上限 */
    public void checkDeckLimit(Long userId) {
        Long count = deckMapper.selectCount(Wrappers.<BizUserDeck>lambdaQuery()
                .eq(BizUserDeck::getUserId, userId)
                .eq(BizUserDeck::getDelFlag, "0"));
        if (count != null && count >= MAX_DECKS_PER_USER) {
            throw new BusinessException(AppMessages.DECK_LIMIT_EXCEEDED);
        }
    }

    /** 保持原顺序去重并剔除 null */
    public List<Long> distinctIds(List<Long> ids) {
        List<Long> result = new ArrayList<Long>();
        if (CollectionUtils.isEmpty(ids)) {
            return result;
        }
        Set<Long> seen = new HashSet<Long>();
        for (Long id : ids) {
            if (id != null && seen.add(id)) {
                result.add(id);
            }
        }
        return result;
    }

    /** 将已解析的卡片文本条目批处理落库并加入目标卡组（v5.1） */
    public DeckImportTextResultVO importParsedCards(Long userId, Long deckId, String detectedFormat,
                                                    List<ImportCardItem> items, List<String> parseErrors,
                                                    Long subjectId, boolean skipDuplicates) {
        DeckImportTextResultVO result = new DeckImportTextResultVO();
        result.setDetectedFormat(detectedFormat == null ? "AUTO" : detectedFormat);
        if (parseErrors != null && !parseErrors.isEmpty()) {
            result.setErrors(new ArrayList<String>(parseErrors));
        }
        int existingCount = deckCardMapper.countByDeck(deckId);
        int remaining = Math.max(0, MAX_CARDS_PER_DECK - existingCount);
        Set<String> seenFronts = new HashSet<String>();
        if (skipDuplicates) {
            List<DeckCardVO> existingCards = deckCardMapper.selectDeckCards(deckId, userId, null);
            if (!CollectionUtils.isEmpty(existingCards)) {
                for (DeckCardVO c : existingCards) {
                    if (c != null && c.getFrontContent() != null) {
                        seenFronts.add(normalizeFront(c.getFrontContent()));
                    }
                }
            }
        }
        long targetSubjectId = subjectId != null && subjectId.longValue() > 0L ? subjectId.longValue() : 1L;
        int order = deckCardMapper.maxSortOrder(deckId);
        int created = 0;
        int skipped = 0;
        boolean truncated = false;
        if (items != null) {
            for (ImportCardItem item : items) {
                if (item == null || item.getFrontContent() == null || item.getBackContent() == null) {
                    skipped++;
                    continue;
                }
                String front = item.getFrontContent().trim();
                String back = item.getBackContent().trim();
                if (front.isEmpty() || back.isEmpty()) {
                    skipped++;
                    continue;
                }
                String norm = normalizeFront(front);
                if (skipDuplicates && seenFronts.contains(norm)) {
                    skipped++;
                    continue;
                }
                if (created >= remaining) {
                    truncated = true;
                    break;
                }
                BizCard card = new BizCard();
                card.setSubjectId(Long.valueOf(targetSubjectId));
                card.setCardType(item.getCardType() == null || item.getCardType().trim().isEmpty()
                        ? "QA" : item.getCardType().trim().toUpperCase());
                card.setFrontContent(front);
                card.setBackContent(back);
                int diff = item.getDifficultyLevel() == null ? 3 : item.getDifficultyLevel().intValue();
                card.setDifficultyLevel(Integer.valueOf(Math.max(1, Math.min(5, diff))));
                card.setAuditStatus(CardAuditStatus.APPROVED.getCode());
                card.setCreateBy(userId);
                card.setDelFlag("0");
                cardService.save(card);

                BizUserDeckCard link = new BizUserDeckCard();
                link.setDeckId(deckId);
                link.setCardId(card.getCardId());
                link.setSortOrder(++order);
                deckCardMapper.insert(link);

                seenFronts.add(norm);
                created++;
            }
        }
        result.setCreatedCount(Integer.valueOf(created));
        result.setSkippedCount(Integer.valueOf(skipped));
        result.setTotalInDeck(Integer.valueOf(existingCount + created));
        result.setTruncated(Boolean.valueOf(truncated));
        return result;
    }

    private String normalizeFront(String raw) {
        return raw.trim().toLowerCase().replaceAll("\\s+", "");
    }

    public UserDeckVO toVO(BizUserDeck deck, int cardCount) {
        UserDeckVO vo = new UserDeckVO();
        vo.setDeckId(deck.getDeckId());
        vo.setUserId(deck.getUserId());
        vo.setDeckName(deck.getDeckName());
        vo.setDescription(deck.getDescription());
        vo.setCoverTheme(deck.getCoverTheme());
        vo.setIsPublic(deck.getIsPublic());
        vo.setShareCode(deck.getShareCode());
        vo.setCloneCount(deck.getCloneCount() == null ? 0 : deck.getCloneCount());
        vo.setCardCount(cardCount);
        vo.setMasteredCount(0);
        vo.setCreateTime(deck.getCreateTime());
        return vo;
    }

    public String abbreviate(String value, int max) {
        if (value == null) {
            return "";
        }
        return value.length() <= max ? value : value.substring(0, max);
    }
}
