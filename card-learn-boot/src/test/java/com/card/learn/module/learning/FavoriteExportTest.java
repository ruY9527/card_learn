package com.card.learn.module.learning;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.card.learn.common.exception.BusinessException;
import com.card.learn.module.learning.mapper.BizUserFavoriteMapper;
import com.card.learn.module.learning.model.vo.FavoriteCardVO;
import com.card.learn.module.learning.model.vo.FavoriteExportVO;
import com.card.learn.module.learning.service.impl.FavoriteServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.Collections;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 收藏夹 Markdown 导出单元测试（v4.1）
 */
@ExtendWith(MockitoExtension.class)
class FavoriteExportTest {

    @Mock
    private BizUserFavoriteMapper favoriteMapper;

    private FavoriteServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new FavoriteServiceImpl(favoriteMapper);
    }

    @Test
    void exportsFavoritesWithRemarkAndAnswer() {
        FavoriteCardVO card = new FavoriteCardVO();
        card.setCardId(11L);
        card.setSubjectId(2L);
        card.setSubjectName("操作系统");
        card.setFrontContent("什么是死锁的四个必要条件？");
        card.setBackContent("互斥、占有且等待、不可抢占、循环等待");
        card.setRemark("常考大题口诀");
        card.setFavoriteTime(LocalDateTime.of(2026, 12, 25, 10, 30, 0));

        Page<FavoriteCardVO> page = new Page<FavoriteCardVO>(1, 500);
        page.setRecords(Collections.singletonList(card));
        when(favoriteMapper.selectFavoritePage(any(), eq(9L), eq(2L))).thenReturn(page);

        FavoriteExportVO vo = service.exportMarkdown(9L, 2L);

        assertEquals(1, vo.getCardCount());
        assertEquals("text/markdown;charset=utf-8", vo.getMimeType());
        assertTrue(vo.getFileName().startsWith("favorites-") && vo.getFileName().endsWith(".md"));
        assertTrue(vo.getContent().contains("[操作系统]"));
        assertTrue(vo.getContent().contains("什么是死锁的四个必要条件？"));
        assertTrue(vo.getContent().contains("互斥、占有且等待、不可抢占、循环等待"));
        assertTrue(vo.getContent().contains("个人备注：常考大题口诀"));
        assertTrue(vo.getContent().contains("2026-12-25 10:30:00"));
    }

    @Test
    void filtersBySubjectId() {
        Page<FavoriteCardVO> page = new Page<FavoriteCardVO>(1, 500);
        page.setRecords(Collections.<FavoriteCardVO>emptyList());
        when(favoriteMapper.selectFavoritePage(any(), eq(5L), eq(4L))).thenReturn(page);

        FavoriteExportVO vo = service.exportMarkdown(5L, 4L);

        assertEquals(0, vo.getCardCount());
        verify(favoriteMapper).selectFavoritePage(any(), eq(5L), eq(4L));
    }

    @Test
    void handlesEmptyFavoritesGracefully() {
        when(favoriteMapper.selectFavoritePage(any(), eq(5L), eq((Long) null))).thenReturn(null);

        FavoriteExportVO vo = service.exportMarkdown(5L, null);

        assertEquals(0, vo.getCardCount());
        assertTrue(vo.getContent().contains("当前收藏夹为空"));
    }

    @Test
    void rejectsAnonymousUser() {
        assertThrows(BusinessException.class, () -> service.exportMarkdown(null, null));
    }
}
