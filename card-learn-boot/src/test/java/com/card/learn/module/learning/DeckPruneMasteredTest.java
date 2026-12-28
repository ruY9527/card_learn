package com.card.learn.module.learning;

import com.card.learn.common.exception.BusinessException;
import com.card.learn.module.content.service.IBizCardService;
import com.card.learn.module.learning.mapper.BizUserDeckCardMapper;
import com.card.learn.module.learning.mapper.BizUserDeckMapper;
import com.card.learn.module.learning.mapper.BizUserFavoriteMapper;
import com.card.learn.module.learning.mapper.WrongBookMapper;
import com.card.learn.module.learning.model.entity.BizUserDeck;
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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 卡组一键移出已掌握卡片单元测试（v4.6）
 */
@ExtendWith(MockitoExtension.class)
class DeckPruneMasteredTest {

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
    void prunesOnlyMasteredCardsAndReturnsRemainingCount() {
        when(deckMapper.selectById(10L)).thenReturn(deck(10L, 7L));
        when(deckCardMapper.selectDeckCards(eq(10L), eq(7L), isNull()))
                .thenReturn(Arrays.asList(card(1L, 2), card(2L, 1), card(3L, 2), card(4L, 0)));
        when(deckCardMapper.delete(any())).thenReturn(2);

        UserDeckVO vo = service.pruneMastered(7L, 10L);

        assertEquals(Integer.valueOf(2), vo.getCardCount());
        verify(deckCardMapper).delete(any());
    }

    @Test
    void returnsOriginalCountWhenNoMasteredCards() {
        when(deckMapper.selectById(10L)).thenReturn(deck(10L, 7L));
        when(deckCardMapper.selectDeckCards(eq(10L), eq(7L), isNull()))
                .thenReturn(Arrays.asList(card(1L, 1), card(2L, 0)));

        UserDeckVO vo = service.pruneMastered(7L, 10L);

        assertEquals(Integer.valueOf(2), vo.getCardCount());
        verify(deckCardMapper, never()).delete(any());
    }

    @Test
    void rejectsForeignDeck() {
        when(deckMapper.selectById(10L)).thenReturn(deck(10L, 99L));
        assertThrows(BusinessException.class, () -> service.pruneMastered(7L, 10L));
    }

    private BizUserDeck deck(Long deckId, Long userId) {
        BizUserDeck d = new BizUserDeck();
        d.setDeckId(deckId);
        d.setUserId(userId);
        d.setDeckName("专项卡组");
        d.setDelFlag("0");
        d.setIsPublic(0);
        return d;
    }

    private DeckCardVO card(Long cardId, Integer status) {
        DeckCardVO c = new DeckCardVO();
        c.setCardId(cardId);
        c.setStatus(status);
        return c;
    }
}
