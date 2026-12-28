package com.card.learn.module.learning;

import com.card.learn.common.exception.BusinessException;
import com.card.learn.common.model.Result;
import com.card.learn.infrastructure.security.SecurityUtils;
import com.card.learn.module.content.model.entity.BizCard;
import com.card.learn.module.content.model.vo.ImportCardItem;
import com.card.learn.module.content.service.IBizCardService;
import com.card.learn.module.content.service.ICardTransferService;
import com.card.learn.module.content.transfer.CardFileParser;
import com.card.learn.module.learning.controller.UserDeckController;
import com.card.learn.module.learning.mapper.BizUserDeckCardMapper;
import com.card.learn.module.learning.mapper.BizUserDeckMapper;
import com.card.learn.module.learning.model.dto.DeckImportTextDTO;
import com.card.learn.module.learning.model.vo.DeckCardVO;
import com.card.learn.module.learning.model.vo.DeckImportTextResultVO;
import com.card.learn.module.learning.service.IUserDeckService;
import com.card.learn.module.learning.support.UserDeckPackSupport;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Arrays;
import java.util.Collections;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * v5.1 卡组文本一键入库单测
 */
@ExtendWith(MockitoExtension.class)
class DeckImportTextTest {

    @Mock private IUserDeckService deckService;
    @Mock private ICardTransferService cardTransferService;
    @Mock private SecurityUtils securityUtils;
    @Mock private BizUserDeckMapper deckMapper;
    @Mock private BizUserDeckCardMapper deckCardMapper;
    @Mock private IBizCardService cardService;

    @Test
    void controllerRejectsEmptyContent() {
        UserDeckController controller = new UserDeckController(
                deckService, cardTransferService, new CardFileParser(new ObjectMapper()), securityUtils);
        when(securityUtils.getCurrentUserId()).thenReturn(7L);
        DeckImportTextDTO dto = new DeckImportTextDTO();
        dto.setContent("   ");
        assertThrows(BusinessException.class, () -> controller.importText(10L, dto));
    }

    @Test
    void controllerParsesAndDelegatesToService() {
        UserDeckController controller = new UserDeckController(
                deckService, cardTransferService, new CardFileParser(new ObjectMapper()), securityUtils);
        when(securityUtils.getCurrentUserId()).thenReturn(7L);
        DeckImportTextResultVO stub = new DeckImportTextResultVO();
        stub.setDetectedFormat("ANKI_TSV");
        stub.setCreatedCount(2);
        stub.setSkippedCount(0);
        stub.setTotalInDeck(2);
        stub.setTruncated(false);
        when(deckService.importParsedCards(eq(7L), eq(10L), eq("ANKI_TSV"), anyList(), anyList(),
                eq(1L), eq(true))).thenReturn(stub);

        DeckImportTextDTO dto = new DeckImportTextDTO();
        dto.setFormat("ANKI_TSV");
        dto.setSubjectId(1L);
        dto.setContent("Q1\tA1\nQ2\tA2\n");
        Result<DeckImportTextResultVO> res = controller.importText(10L, dto);
        assertEquals(2, res.getData().getCreatedCount());
        assertEquals("ANKI_TSV", res.getData().getDetectedFormat());
    }

    @Test
    void packSupportSkipsDuplicatesAndSavesNewCards() {
        UserDeckPackSupport support = new UserDeckPackSupport(deckMapper, deckCardMapper, cardService);
        DeckCardVO existing = new DeckCardVO();
        existing.setFrontContent("TCP 三次握手");
        when(deckCardMapper.countByDeck(10L)).thenReturn(1);
        when(deckCardMapper.selectDeckCards(10L, 7L, null)).thenReturn(Collections.singletonList(existing));
        when(deckCardMapper.maxSortOrder(10L)).thenReturn(1);
        when(cardService.save(any(BizCard.class))).thenAnswer(inv -> {
            BizCard c = inv.getArgument(0);
            c.setCardId(101L);
            return true;
        });

        ImportCardItem dup = new ImportCardItem();
        dup.setFrontContent("tcp三次握手");
        dup.setBackContent("重复");
        ImportCardItem fresh = new ImportCardItem();
        fresh.setFrontContent("UDP 特点");
        fresh.setBackContent("无连接不可靠");
        fresh.setDifficultyLevel(2);

        DeckImportTextResultVO res = support.importParsedCards(
                7L, 10L, "JSON", Arrays.asList(dup, fresh), Collections.<String>emptyList(), 1L, true);

        assertEquals(1, res.getCreatedCount());
        assertEquals(1, res.getSkippedCount());
        assertEquals(2, res.getTotalInDeck());
        assertFalse(res.getTruncated());
        verify(cardService).save(any(BizCard.class));
        verify(deckCardMapper).insert(any());
    }
}
