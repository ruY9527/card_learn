package com.card.learn.module.learning;

import com.card.learn.common.exception.BusinessException;
import com.card.learn.module.content.service.IBizCardService;
import com.card.learn.module.learning.mapper.BizUserDeckCardMapper;
import com.card.learn.module.learning.mapper.BizUserDeckMapper;
import com.card.learn.module.learning.mapper.BizUserFavoriteMapper;
import com.card.learn.module.learning.mapper.WrongBookMapper;
import com.card.learn.module.learning.model.entity.BizUserDeck;
import com.card.learn.module.learning.model.entity.BizUserDeckCard;
import com.card.learn.module.learning.model.vo.DeckCardVO;
import com.card.learn.module.learning.model.vo.UserDeckVO;
import com.card.learn.module.learning.service.impl.UserDeckServiceImpl;
import com.card.learn.module.learning.support.UserDeckPackSupport;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Arrays;
import java.util.Collections;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 自定义卡组合并单元测试（v4.5）
 */
@ExtendWith(MockitoExtension.class)
class DeckMergeTest {

    @Mock
    private BizUserDeckMapper deckMapper;
    @Mock
    private BizUserDeckCardMapper deckCardMapper;
    @Mock
    private IBizCardService cardService;
    @Mock
    private WrongBookMapper wrongBookMapper;
    @Mock
    private BizUserFavoriteMapper favoriteMapper;

    private UserDeckServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new UserDeckServiceImpl(deckMapper, deckCardMapper, wrongBookMapper, favoriteMapper,
                null, null, null,
                new UserDeckPackSupport(deckMapper, deckCardMapper, cardService));
    }

    @Test
    void mergesDecksAndDeduplicatesExistingCards() {
        when(deckMapper.selectById(1L)).thenReturn(deck(1L, 7L, "目标卡组"));
        when(deckMapper.selectById(2L)).thenReturn(deck(2L, 7L, "源卡组"));
        when(deckCardMapper.selectDeckCards(eq(2L), eq(7L), isNull()))
                .thenReturn(Arrays.asList(card(101L), card(102L), card(103L)));
        when(deckCardMapper.countByDeck(1L)).thenReturn(1);
        BizUserDeckCard existing = new BizUserDeckCard();
        existing.setDeckId(1L);
        existing.setCardId(101L);
        when(deckCardMapper.selectList(any())).thenReturn(Collections.singletonList(existing));
        when(deckCardMapper.maxSortOrder(1L)).thenReturn(1);

        UserDeckVO vo = service.mergeDecks(7L, 1L, 2L);

        assertEquals(Integer.valueOf(3), vo.getCardCount());
        verify(deckCardMapper, times(2)).insert(any(BizUserDeckCard.class));
    }

    @Test
    void rejectsSelfMerge() {
        assertThrows(BusinessException.class, () -> service.mergeDecks(7L, 1L, 1L));
    }

    @Test
    void rejectsForeignSourceDeck() {
        when(deckMapper.selectById(1L)).thenReturn(deck(1L, 7L, "目标"));
        when(deckMapper.selectById(2L)).thenReturn(deck(2L, 999L, "他人卡组"));
        assertThrows(BusinessException.class, () -> service.mergeDecks(7L, 1L, 2L));
    }

    @Test
    void rejectsWhenExceedsMaxCardsPerDeck() {
        when(deckMapper.selectById(1L)).thenReturn(deck(1L, 7L, "目标"));
        when(deckMapper.selectById(2L)).thenReturn(deck(2L, 7L, "源"));
        when(deckCardMapper.selectDeckCards(eq(2L), eq(7L), isNull()))
                .thenReturn(Collections.singletonList(card(201L)));
        when(deckCardMapper.countByDeck(1L)).thenReturn(500);
        when(deckCardMapper.selectList(any())).thenReturn(Collections.<BizUserDeckCard>emptyList());

        assertThrows(BusinessException.class, () -> service.mergeDecks(7L, 1L, 2L));
    }

    private BizUserDeck deck(Long deckId, Long userId, String name) {
        BizUserDeck d = new BizUserDeck();
        d.setDeckId(deckId);
        d.setUserId(userId);
        d.setDeckName(name);
        d.setDelFlag("0");
        d.setIsPublic(0);
        return d;
    }

    private DeckCardVO card(Long cardId) {
        DeckCardVO c = new DeckCardVO();
        c.setCardId(cardId);
        return c;
    }
}
