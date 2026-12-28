package com.card.learn.module.learning;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.card.learn.common.exception.BusinessException;
import com.card.learn.module.content.service.IBizCardService;
import com.card.learn.module.learning.mapper.BizUserDeckCardMapper;
import com.card.learn.module.learning.mapper.BizUserDeckMapper;
import com.card.learn.module.learning.mapper.BizUserFavoriteMapper;
import com.card.learn.module.learning.mapper.WrongBookMapper;
import com.card.learn.module.learning.model.dto.DeckFromFavoritesDTO;
import com.card.learn.module.learning.model.entity.BizUserDeck;
import com.card.learn.module.learning.model.entity.BizUserDeckCard;
import com.card.learn.module.learning.model.vo.FavoriteCardVO;
import com.card.learn.module.learning.model.vo.UserDeckVO;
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
 * 收藏夹一键打包专项卡组单元测试（v4.0）
 */
@ExtendWith(MockitoExtension.class)
class DeckFromFavoritesTest {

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
        Page<FavoriteCardVO> page = new Page<FavoriteCardVO>(1, 100);
        page.setRecords(Arrays.asList(favoriteCard(101L), favoriteCard(102L), favoriteCard(101L)));
        when(favoriteMapper.selectFavoritePage(any(), eq(7L), eq(1L))).thenReturn(page);
        doAnswer(inv -> {
            BizUserDeck d = inv.getArgument(0);
            d.setDeckId(99L);
            return 1;
        }).when(deckMapper).insert(any(BizUserDeck.class));

        DeckFromFavoritesDTO dto = new DeckFromFavoritesDTO();
        dto.setSubjectId(1L);
        dto.setDeckName("收藏专项卡组");
        UserDeckVO vo = service.createFromFavorites(7L, dto);

        assertEquals(Long.valueOf(99L), vo.getDeckId());
        assertEquals("收藏专项卡组", vo.getDeckName());
        assertEquals(Integer.valueOf(0), vo.getIsPublic());
        assertEquals(Integer.valueOf(2), vo.getCardCount());
        verify(deckCardMapper, times(2)).insert(any(BizUserDeckCard.class));
    }

    @Test
    void rejectsWhenNoFavorites() {
        when(deckMapper.selectCount(any())).thenReturn(0L);
        Page<FavoriteCardVO> empty = new Page<FavoriteCardVO>(1, 100);
        empty.setRecords(Collections.<FavoriteCardVO>emptyList());
        when(favoriteMapper.selectFavoritePage(any(), eq(7L), isNull())).thenReturn(empty);

        assertThrows(BusinessException.class, () -> service.createFromFavorites(7L, new DeckFromFavoritesDTO()));
        verify(deckMapper, never()).insert(any(BizUserDeck.class));
    }

    @Test
    void rejectsWhenDeckLimitExceeded() {
        when(deckMapper.selectCount(any())).thenReturn(30L);
        assertThrows(BusinessException.class, () -> service.createFromFavorites(7L, new DeckFromFavoritesDTO()));
        verify(deckMapper, never()).insert(any(BizUserDeck.class));
    }

    @Test
    void clampsLimitIntoValidRange() {
        when(deckMapper.selectCount(any())).thenReturn(0L);
        Page<FavoriteCardVO> page = new Page<FavoriteCardVO>(1, 500);
        page.setRecords(Collections.singletonList(favoriteCard(201L)));
        ArgumentCaptor<Page<FavoriteCardVO>> captor = ArgumentCaptor.forClass(Page.class);
        when(favoriteMapper.selectFavoritePage(captor.capture(), eq(7L), isNull())).thenReturn(page);

        DeckFromFavoritesDTO dto = new DeckFromFavoritesDTO();
        dto.setLimit(9999);
        service.createFromFavorites(7L, dto);

        assertEquals(500L, captor.getValue().getSize());
    }

    private FavoriteCardVO favoriteCard(long cardId) {
        FavoriteCardVO vo = new FavoriteCardVO();
        vo.setCardId(cardId);
        return vo;
    }
}
