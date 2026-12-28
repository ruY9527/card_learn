package com.card.learn.module.learning;

import com.card.learn.common.exception.BusinessException;
import com.card.learn.module.content.model.entity.BizCard;
import com.card.learn.module.content.service.IBizCardService;
import com.card.learn.module.learning.mapper.BizUserDeckCardMapper;
import com.card.learn.module.learning.mapper.BizUserDeckMapper;
import com.card.learn.module.learning.mapper.BizUserFavoriteMapper;
import com.card.learn.module.learning.mapper.WrongBookMapper;
import com.card.learn.module.learning.model.dto.DeckCardDTO;
import com.card.learn.module.learning.model.dto.UserDeckDTO;
import com.card.learn.module.learning.model.entity.BizUserDeck;
import com.card.learn.module.learning.model.entity.BizUserDeckCard;
import com.card.learn.module.learning.model.vo.DeckCardVO;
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
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 自定义卡组服务单元测试：IDOR 归属校验、数量上限、公开克隆与已审核过滤。
 */
@ExtendWith(MockitoExtension.class)
class UserDeckServiceTest {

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

    private BizUserDeck deck(long deckId, long ownerId, int isPublic, String shareCode) {
        BizUserDeck deck = new BizUserDeck();
        deck.setDeckId(deckId);
        deck.setUserId(ownerId);
        deck.setDeckName("考前必背");
        deck.setCoverTheme("indigo");
        deck.setIsPublic(isPublic);
        deck.setShareCode(shareCode);
        deck.setDelFlag("0");
        deck.setCloneCount(0);
        return deck;
    }

    private UserDeckDTO dto(String name, int isPublic) {
        UserDeckDTO dto = new UserDeckDTO();
        dto.setDeckName(name);
        dto.setIsPublic(isPublic);
        dto.setCoverTheme("indigo");
        return dto;
    }

    @Test
    void update_otherUsersDeck_isRejected() {
        when(deckMapper.selectById(11L)).thenReturn(deck(11L, 99L, 0, null));
        UserDeckDTO request = dto("改名", 0);
        request.setDeckId(11L);

        assertThrows(BusinessException.class, () -> service.update(7L, request));
        verify(deckMapper, never()).updateById(any(BizUserDeck.class));
    }

    @Test
    void delete_otherUsersDeck_isRejected() {
        when(deckMapper.selectById(11L)).thenReturn(deck(11L, 99L, 0, null));

        assertThrows(BusinessException.class, () -> service.delete(7L, 11L));
        verify(deckMapper, never()).deleteById(anyLong());
    }

    @Test
    void listCards_otherUsersDeck_isRejected() {
        when(deckMapper.selectById(11L)).thenReturn(deck(11L, 99L, 0, null));

        assertThrows(BusinessException.class, () -> service.listCards(7L, 11L));
        verify(deckCardMapper, never()).selectDeckCards(anyLong(), anyLong(), any());
    }

    @Test
    void create_deckLimitReached_isRejected() {
        when(deckMapper.selectCount(any())).thenReturn(30L);

        assertThrows(BusinessException.class, () -> service.create(7L, dto("新卡组", 0)));
        verify(deckMapper, never()).insert(any(BizUserDeck.class));
    }

    @Test
    void addCards_deckCardLimitReached_isRejected() {
        when(deckMapper.selectById(11L)).thenReturn(deck(11L, 7L, 0, null));
        when(deckCardMapper.countByDeck(11L)).thenReturn(500);

        DeckCardDTO request = new DeckCardDTO();
        request.setDeckId(11L);
        request.setCardIds(Collections.singletonList(100L));

        assertThrows(BusinessException.class, () -> service.addCards(7L, request));
        verify(deckCardMapper, never()).insert(any(BizUserDeckCard.class));
    }

    @Test
    void clone_privateDeck_isRejected() {
        when(deckMapper.selectByShareCode("ABCDEFGH")).thenReturn(deck(11L, 99L, 0, "ABCDEFGH"));

        assertThrows(BusinessException.class, () -> service.clone(7L, "ABCDEFGH"));
        verify(deckMapper, never()).insert(any(BizUserDeck.class));
    }

    @Test
    void clone_invalidShareCode_isRejected() {
        assertThrows(BusinessException.class, () -> service.clone(7L, "bad"));
        verify(deckMapper, never()).insert(any(BizUserDeck.class));
    }

    @Test
    void clone_publicDeck_onlyCopiesApprovedCards() {
        when(deckMapper.selectCount(any())).thenReturn(1L);
        when(deckMapper.selectByShareCode("ABCDEFGH")).thenReturn(deck(11L, 99L, 1, "ABCDEFGH"));

        DeckCardVO approved = new DeckCardVO();
        approved.setCardId(100L);
        DeckCardVO pending = new DeckCardVO();
        pending.setCardId(101L);
        when(deckCardMapper.selectDeckCards(anyLong(), anyLong(), any()))
                .thenReturn(Arrays.asList(approved, pending));

        BizCard card100 = new BizCard();
        card100.setCardId(100L);
        card100.setAuditStatus("1");
        card100.setFrontContent("{{c1::答案}}");
        BizCard card101 = new BizCard();
        card101.setCardId(101L);
        card101.setAuditStatus("0");
        card101.setFrontContent("待审批");
        when(cardService.listByIds(any())).thenReturn(Arrays.asList(card100, card101));

        service.clone(7L, "ABCDEFGH");

        ArgumentCaptor<BizUserDeckCard> captor = ArgumentCaptor.forClass(BizUserDeckCard.class);
        verify(deckCardMapper).insert(captor.capture());
        List<BizUserDeckCard> saved = captor.getAllValues();
        assertEquals(1, saved.size());
        assertEquals(100L, saved.get(0).getCardId().longValue());
        verify(deckMapper).incrementCloneCount(11L);
    }
}
