package com.card.learn.module.learning.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.card.learn.common.constant.AppMessages;
import com.card.learn.common.constant.CardAuditStatus;
import com.card.learn.common.exception.BusinessException;
import com.card.learn.module.content.model.entity.BizCard;
import com.card.learn.module.content.service.IBizCardService;
import com.card.learn.module.content.util.ClozeSyntaxUtil;
import com.card.learn.module.learning.mapper.BizUserDeckCardMapper;
import com.card.learn.module.learning.mapper.BizUserDeckMapper;
import com.card.learn.module.learning.mapper.WrongBookMapper;
import com.card.learn.module.learning.model.dto.DeckCardDTO;
import com.card.learn.module.learning.model.dto.DeckFromWrongBookDTO;
import com.card.learn.module.learning.model.dto.UserDeckDTO;
import com.card.learn.module.learning.model.entity.BizUserDeck;
import com.card.learn.module.learning.model.entity.BizUserDeckCard;
import com.card.learn.module.learning.model.vo.DeckCardVO;
import com.card.learn.module.learning.model.vo.DeckShareVO;
import com.card.learn.module.learning.model.vo.UserDeckVO;
import com.card.learn.module.learning.model.vo.WrongCardVO;
import com.card.learn.module.learning.service.IUserDeckService;
import com.card.learn.module.learning.support.ShareCodeGenerator;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.CollectionUtils;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * 用户自定义卡组服务实现（含归属权校验与公开分享克隆）
 */
@Service
@RequiredArgsConstructor
public class UserDeckServiceImpl implements IUserDeckService {

    private static final int MAX_DECKS_PER_USER = 30;

    private static final int MAX_CARDS_PER_DECK = 500;

    private final BizUserDeckMapper deckMapper;

    private final BizUserDeckCardMapper deckCardMapper;

    private final IBizCardService cardService;

    private final WrongBookMapper wrongBookMapper;

    @Override
    public List<UserDeckVO> list(Long userId) {
        requireUser(userId);
        return deckMapper.selectDecksWithStats(userId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public UserDeckVO create(Long userId, UserDeckDTO dto) {
        requireUser(userId);
        checkDeckLimit(userId);
        BizUserDeck deck = new BizUserDeck();
        applyDto(deck, dto);
        deck.setUserId(userId);
        deck.setDelFlag("0");
        deck.setCloneCount(0);
        deckMapper.insert(deck);
        return toVO(deck, 0);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void update(Long userId, UserDeckDTO dto) {
        requireUser(userId);
        BizUserDeck deck = requireOwnedDeck(userId, dto == null ? null : dto.getDeckId());
        applyDto(deck, dto);
        deckMapper.updateById(deck);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void delete(Long userId, Long deckId) {
        requireUser(userId);
        BizUserDeck deck = requireOwnedDeck(userId, deckId);
        deckCardMapper.delete(Wrappers.<BizUserDeckCard>lambdaQuery()
                .eq(BizUserDeckCard::getDeckId, deck.getDeckId()));
        deckMapper.deleteById(deck.getDeckId());
    }

    @Override
    public List<DeckCardVO> listCards(Long userId, Long deckId) {
        requireUser(userId);
        requireOwnedDeck(userId, deckId);
        List<DeckCardVO> cards = deckCardMapper.selectDeckCards(deckId, userId, null);
        fillClozeCount(cards);
        return cards;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int addCards(Long userId, DeckCardDTO dto) {
        requireUser(userId);
        BizUserDeck deck = requireOwnedDeck(userId, dto == null ? null : dto.getDeckId());
        List<Long> requested = distinctIds(dto.getCardIds());
        if (requested.isEmpty()) {
            return 0;
        }
        int existingCount = deckCardMapper.countByDeck(deck.getDeckId());
        if (existingCount + requested.size() > MAX_CARDS_PER_DECK) {
            throw new BusinessException(AppMessages.DECK_CARD_LIMIT_EXCEEDED);
        }
        List<BizCard> cards = cardService.listByIds(requested);
        Set<Long> approvedIds = new HashSet<Long>();
        for (BizCard card : cards) {
            if (card != null && (card.getAuditStatus() == null
                    || CardAuditStatus.isApproved(card.getAuditStatus()))) {
                approvedIds.add(card.getCardId());
            }
        }
        List<BizUserDeckCard> linked = deckCardMapper.selectList(Wrappers.<BizUserDeckCard>lambdaQuery()
                .eq(BizUserDeckCard::getDeckId, deck.getDeckId())
                .in(BizUserDeckCard::getCardId, requested));
        for (BizUserDeckCard row : linked) {
            approvedIds.remove(row.getCardId());
        }
        int order = deckCardMapper.maxSortOrder(deck.getDeckId());
        int added = 0;
        for (BizCard card : cards) {
            if (card == null || !approvedIds.contains(card.getCardId())) {
                continue;
            }
            BizUserDeckCard link = new BizUserDeckCard();
            link.setDeckId(deck.getDeckId());
            link.setCardId(card.getCardId());
            link.setSortOrder(++order);
            deckCardMapper.insert(link);
            added++;
        }
        return added;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int removeCards(Long userId, Long deckId, List<Long> cardIds) {
        requireUser(userId);
        BizUserDeck deck = requireOwnedDeck(userId, deckId);
        List<Long> ids = distinctIds(cardIds);
        if (ids.isEmpty()) {
            return 0;
        }
        return deckCardMapper.delete(Wrappers.<BizUserDeckCard>lambdaQuery()
                .eq(BizUserDeckCard::getDeckId, deck.getDeckId())
                .in(BizUserDeckCard::getCardId, ids));
    }

    @Override
    public DeckShareVO previewShare(Long userId, String shareCode) {
        requireUser(userId);
        BizUserDeck deck = requirePublicDeck(shareCode);
        DeckShareVO vo = new DeckShareVO();
        vo.setDeckId(deck.getDeckId());
        vo.setDeckName(deck.getDeckName());
        vo.setDescription(deck.getDescription());
        vo.setCoverTheme(deck.getCoverTheme());
        vo.setCloneCount(deck.getCloneCount() == null ? 0 : deck.getCloneCount());
        vo.setCardCount(deckCardMapper.countByDeck(deck.getDeckId()));
        List<DeckCardVO> samples = deckCardMapper.selectDeckCards(deck.getDeckId(), userId, 10);
        fillClozeCount(samples);
        vo.setSampleCards(samples);
        return vo;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public UserDeckVO clone(Long userId, String shareCode) {
        requireUser(userId);
        checkDeckLimit(userId);
        BizUserDeck source = requirePublicDeck(shareCode);

        BizUserDeck copy = new BizUserDeck();
        copy.setUserId(userId);
        copy.setDeckName(abbreviate(source.getDeckName() + "（克隆）", 64));
        copy.setDescription(source.getDescription());
        copy.setCoverTheme(source.getCoverTheme());
        copy.setIsPublic(0);
        copy.setShareCode(null);
        copy.setCloneCount(0);
        copy.setDelFlag("0");
        deckMapper.insert(copy);

        List<Long> cardIds = new ArrayList<Long>();
        List<DeckCardVO> sourceCards = deckCardMapper.selectDeckCards(source.getDeckId(), source.getUserId(), null);
        for (DeckCardVO item : sourceCards) {
            cardIds.add(item.getCardId());
        }
        int copied = 0;
        if (!cardIds.isEmpty()) {
            List<BizCard> cards = cardService.listByIds(cardIds);
            int order = 0;
            for (BizCard card : cards) {
                // 分享克隆只允许 audit_status = '1' 的已审核卡片
                if (card == null || !CardAuditStatus.isApproved(card.getAuditStatus())) {
                    continue;
                }
                BizUserDeckCard link = new BizUserDeckCard();
                link.setDeckId(copy.getDeckId());
                link.setCardId(card.getCardId());
                link.setSortOrder(++order);
                deckCardMapper.insert(link);
                copied++;
                if (copied >= MAX_CARDS_PER_DECK) {
                    break;
                }
            }
        }
        deckMapper.incrementCloneCount(source.getDeckId());
        return toVO(copy, copied);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public UserDeckVO createFromWrongBook(Long userId, DeckFromWrongBookDTO dto) {
        requireUser(userId);
        checkDeckLimit(userId);
        Long subjectId = dto == null ? null : dto.getSubjectId();
        int rawLimit = (dto == null || dto.getLimit() == null) ? 100 : dto.getLimit();
        int maxCards = Math.max(1, Math.min(MAX_CARDS_PER_DECK, rawLimit));

        Page<WrongCardVO> page = wrongBookMapper.selectWrongCards(
                new Page<WrongCardVO>(1, maxCards), userId, subjectId, null, "failStreak");
        List<WrongCardVO> wrongCards = page == null ? null : page.getRecords();
        List<Long> rawIds = new ArrayList<Long>();
        if (!CollectionUtils.isEmpty(wrongCards)) {
            for (WrongCardVO wc : wrongCards) {
                if (wc != null && wc.getCardId() != null) {
                    rawIds.add(wc.getCardId());
                }
            }
        }
        List<Long> uniqueIds = distinctIds(rawIds);
        if (uniqueIds.isEmpty()) {
            throw new BusinessException("当前没有可打包的错题卡片");
        }

        String deckName = (dto != null && dto.getDeckName() != null && !dto.getDeckName().trim().isEmpty())
                ? abbreviate(dto.getDeckName().trim(), 50) : "错题专项复习卡组";
        BizUserDeck deck = new BizUserDeck();
        deck.setUserId(userId);
        deck.setDeckName(deckName);
        deck.setDescription("由错题本一键打包生成，共 " + uniqueIds.size() + " 张");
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

    private BizUserDeck requirePublicDeck(String shareCode) {
        if (!ShareCodeGenerator.isValid(shareCode)) {
            throw new BusinessException(AppMessages.SHARE_CODE_INVALID);
        }
        BizUserDeck deck = deckMapper.selectByShareCode(shareCode);
        if (deck == null) {
            throw new BusinessException(AppMessages.SHARE_CODE_INVALID);
        }
        if (deck.getIsPublic() == null || deck.getIsPublic() != 1) {
            throw new BusinessException(AppMessages.DECK_NOT_PUBLIC);
        }
        return deck;
    }

    private BizUserDeck requireOwnedDeck(Long userId, Long deckId) {
        BizUserDeck deck = deckId == null ? null : deckMapper.selectById(deckId);
        if (deck == null || !"0".equals(deck.getDelFlag())) {
            throw new BusinessException(AppMessages.DECK_NOT_FOUND);
        }
        if (!userId.equals(deck.getUserId())) {
            throw new BusinessException(AppMessages.DECK_NO_PERMISSION);
        }
        return deck;
    }

    private void checkDeckLimit(Long userId) {
        Long count = deckMapper.selectCount(Wrappers.<BizUserDeck>lambdaQuery()
                .eq(BizUserDeck::getUserId, userId)
                .eq(BizUserDeck::getDelFlag, "0"));
        if (count != null && count >= MAX_DECKS_PER_USER) {
            throw new BusinessException(AppMessages.DECK_LIMIT_EXCEEDED);
        }
    }

    private void applyDto(BizUserDeck deck, UserDeckDTO dto) {
        if (dto == null) {
            throw new BusinessException(AppMessages.DECK_NOT_FOUND);
        }
        deck.setDeckName(dto.getDeckName());
        deck.setDescription(dto.getDescription());
        deck.setCoverTheme(dto.getCoverTheme() == null ? "indigo" : dto.getCoverTheme());
        boolean publicDeck = dto.getIsPublic() != null && dto.getIsPublic() == 1;
        deck.setIsPublic(publicDeck ? 1 : 0);
        if (publicDeck && !ShareCodeGenerator.isValid(deck.getShareCode())) {
            deck.setShareCode(generateUniqueCode());
        }
        if (!publicDeck) {
            deck.setShareCode(null);
        }
    }

    private String generateUniqueCode() {
        for (int i = 0; i < 10; i++) {
            String code = ShareCodeGenerator.generate();
            if (deckMapper.selectByShareCode(code) == null) {
                return code;
            }
        }
        throw new BusinessException("分享码生成失败，请稍后重试");
    }

    private UserDeckVO toVO(BizUserDeck deck, int cardCount) {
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

    private List<Long> distinctIds(List<Long> ids) {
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

    private void fillClozeCount(List<DeckCardVO> cards) {
        if (CollectionUtils.isEmpty(cards)) {
            return;
        }
        for (DeckCardVO card : cards) {
            card.setClozeCount(ClozeSyntaxUtil.countBlanks(card.getFrontContent()));
        }
    }

    private String abbreviate(String value, int max) {
        if (value == null) {
            return "";
        }
        return value.length() <= max ? value : value.substring(0, max);
    }

    private void requireUser(Long userId) {
        com.card.learn.common.util.Preconditions.requireUser(userId);
    }
}
