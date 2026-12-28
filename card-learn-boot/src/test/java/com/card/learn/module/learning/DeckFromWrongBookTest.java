package com.card.learn.module.learning;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.card.learn.common.exception.BusinessException;
import com.card.learn.module.content.service.IBizCardService;
import com.card.learn.module.learning.mapper.BizUserDeckCardMapper;
import com.card.learn.module.learning.mapper.BizUserDeckMapper;
import com.card.learn.module.learning.mapper.BizUserFavoriteMapper;
import com.card.learn.module.learning.mapper.WrongBookMapper;
import com.card.learn.module.learning.model.dto.DeckFromWrongBookDTO;
import com.card.learn.module.learning.model.entity.BizUserDeck;
import com.card.learn.module.learning.model.entity.BizUserDeckCard;
import com.card.learn.module.learning.model.vo.UserDeckVO;
import com.card.learn.module.learning.model.vo.WrongCardVO;
import com.card.learn.module.learning.service.impl.UserDeckServiceImpl;
import com.card.learn.module.learning.support.UserDeckPackSupport;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Arrays;
import java.util.Collections;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 错题一键打包专项卡组单元测试（v3.9）
 */
@ExtendWith(MockitoExtension.class)
class DeckFromWrongBookTest {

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
    void createsPrivateDeckAndDeduplicatesCards() {
        when(deckMapper.selectCount(any())).thenReturn(2L);
        WrongCardVO w1 = wrongCard(101L);
        WrongCardVO w2 = wrongCard(102L);
        WrongCardVO wDup = wrongCard(101L);
        Page<WrongCardVO> page = new Page<WrongCardVO>(1, 100);
        page.setRecords(Arrays.asList(w1, w2, wDup));
        when(wrongBookMapper.selectWrongCards(any(), eq(7L), eq(1L), isNull(), eq("failStreak")))
                .thenReturn(page);
        doAnswer(inv -> {
            BizUserDeck d = inv.getArgument(0);
            d.setDeckId(99L);
            return 1;
        }).when(deckMapper).insert(any(BizUserDeck.class));

        DeckFromWrongBookDTO dto = new DeckFromWrongBookDTO();
        dto.setSubjectId(1L);
        dto.setDeckName("操作系统错题");
        UserDeckVO vo = service.createFromWrongBook(7L, dto);

        assertEquals(Long.valueOf(99L), vo.getDeckId());
        assertEquals("操作系统错题", vo.getDeckName());
        assertEquals(Integer.valueOf(0), vo.getIsPublic());
        assertEquals(Integer.valueOf(2), vo.getCardCount());
        verify(deckCardMapper, times(2)).insert(any(BizUserDeckCard.class));
    }

    @Test
    void rejectsWhenNoWrongCards() {
        when(deckMapper.selectCount(any())).thenReturn(0L);
        Page<WrongCardVO> empty = new Page<WrongCardVO>(1, 100);
        empty.setRecords(Collections.<WrongCardVO>emptyList());
        when(wrongBookMapper.selectWrongCards(any(), eq(7L), isNull(), isNull(), eq("failStreak")))
                .thenReturn(empty);

        assertThrows(BusinessException.class, () -> service.createFromWrongBook(7L, new DeckFromWrongBookDTO()));
        verify(deckMapper, never()).insert(any(BizUserDeck.class));
    }

    @Test
    void rejectsWhenDeckLimitExceeded() {
        when(deckMapper.selectCount(any())).thenReturn(30L);
        assertThrows(BusinessException.class, () -> service.createFromWrongBook(7L, new DeckFromWrongBookDTO()));
        verify(deckMapper, never()).insert(any(BizUserDeck.class));
    }

    @Test
    void clampsLimitIntoValidRange() {
        when(deckMapper.selectCount(any())).thenReturn(0L);
        Page<WrongCardVO> page = new Page<WrongCardVO>(1, 500);
        page.setRecords(Collections.singletonList(wrongCard(201L)));
        ArgumentCaptor<Page<WrongCardVO>> captor = ArgumentCaptor.forClass(Page.class);
        when(wrongBookMapper.selectWrongCards(captor.capture(), eq(7L), isNull(), isNull(), eq("failStreak")))
                .thenReturn(page);

        DeckFromWrongBookDTO dto = new DeckFromWrongBookDTO();
        dto.setLimit(9999);
        service.createFromWrongBook(7L, dto);

        assertEquals(500L, captor.getValue().getSize());
    }

    private WrongCardVO wrongCard(long cardId) {
        WrongCardVO wc = new WrongCardVO();
        wc.setCardId(cardId);
        return wc;
    }
}
