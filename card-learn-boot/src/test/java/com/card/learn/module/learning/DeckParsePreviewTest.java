package com.card.learn.module.learning;

import com.card.learn.common.exception.BusinessException;
import com.card.learn.common.model.Result;
import com.card.learn.infrastructure.security.SecurityUtils;
import com.card.learn.module.content.service.ICardTransferService;
import com.card.learn.module.content.transfer.CardFileParser;
import com.card.learn.module.learning.controller.UserDeckController;
import com.card.learn.module.learning.model.dto.DeckParsePreviewDTO;
import com.card.learn.module.learning.service.IUserDeckService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.when;

/**
 * v5.0 卡组文本导入预演单测
 */
@ExtendWith(MockitoExtension.class)
class DeckParsePreviewTest {

    @Mock private IUserDeckService deckService;
    @Mock private ICardTransferService cardTransferService;
    @Mock private SecurityUtils securityUtils;

    private UserDeckController controller;

    @BeforeEach
    void setUp() {
        controller = new UserDeckController(
                deckService, cardTransferService, new CardFileParser(new ObjectMapper()), securityUtils);
    }

    @Test
    void rejectsEmptyContent() {
        when(securityUtils.getCurrentUserId()).thenReturn(7L);
        DeckParsePreviewDTO dto = new DeckParsePreviewDTO();
        dto.setContent("   ");
        assertThrows(BusinessException.class, () -> controller.parsePreview(dto));
    }

    @Test
    void parsesJsonCardsPreview() {
        when(securityUtils.getCurrentUserId()).thenReturn(7L);
        DeckParsePreviewDTO dto = new DeckParsePreviewDTO();
        dto.setFormat("JSON");
        dto.setContent("[{\"front_content\":\"TCP握手\",\"back_content\":\"三次握手\",\"difficulty_level\":3}]");
        Result<Map<String, Object>> res = controller.parsePreview(dto);
        assertEquals("JSON", res.getData().get("detectedFormat"));
        assertEquals(1, res.getData().get("totalParsed"));
        assertEquals(false, res.getData().get("truncated"));
    }

    @Test
    void parsesAnkiTsvPreview() {
        when(securityUtils.getCurrentUserId()).thenReturn(7L);
        DeckParsePreviewDTO dto = new DeckParsePreviewDTO();
        dto.setFormat("ANKI_TSV");
        dto.setContent("Q1\tA1\nQ2\tA2\n");
        Result<Map<String, Object>> res = controller.parsePreview(dto);
        assertEquals("ANKI_TSV", res.getData().get("detectedFormat"));
        assertEquals(2, res.getData().get("totalParsed"));
    }
}
