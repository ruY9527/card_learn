package com.card.learn.module.learning;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.card.learn.common.exception.BusinessException;
import com.card.learn.module.learning.mapper.BizUserFavoriteMapper;
import com.card.learn.module.learning.mapper.WrongBookMapper;
import com.card.learn.module.learning.model.entity.BizUserFavorite;
import com.card.learn.module.learning.model.vo.WrongBookExportVO;
import com.card.learn.module.learning.model.vo.WrongCardVO;
import com.card.learn.module.learning.service.IWeakPointService;
import com.card.learn.module.learning.service.impl.FavoriteServiceImpl;
import com.card.learn.module.learning.wrongbook.WrongBookBatchSupport;
import com.card.learn.module.learning.wrongbook.WrongBookMarkdownBuilder;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * v3.8 错题批量移出、Markdown 导出与收藏备注更新单元测试。
 */
@ExtendWith(MockitoExtension.class)
class WrongBookBatchTest {

    @Mock
    private WrongBookMapper wrongBookMapper;

    @Mock
    private IWeakPointService weakPointService;

    @Mock
    private BizUserFavoriteMapper favoriteMapper;

    private WrongBookBatchSupport batchSupport;
    private FavoriteServiceImpl favoriteService;

    @BeforeEach
    void setUp() {
        batchSupport = new WrongBookBatchSupport(wrongBookMapper, weakPointService);
        favoriteService = new FavoriteServiceImpl(favoriteMapper);
    }

    private WrongCardVO wrongCard(long cardId, String subject, String front, String back, int streak) {
        WrongCardVO vo = new WrongCardVO();
        vo.setCardId(cardId);
        vo.setSubjectName(subject);
        vo.setFrontContent(front);
        vo.setBackContent(back);
        vo.setFailStreak(streak);
        vo.setLastStudyTime(LocalDateTime.of(2026, 12, 24, 10, 0));
        return vo;
    }

    @Test
    void batchDismiss_deduplicatesAndResetsWeakPointAndFailStreak() {
        int count = batchSupport.batchDismiss(7L, Arrays.asList(101L, 102L, 101L, 103L, null));

        assertEquals(3, count);
        verify(weakPointService).recordWeakPoint(7L, 101L, 2);
        verify(weakPointService).recordWeakPoint(7L, 102L, 2);
        verify(weakPointService).recordWeakPoint(7L, 103L, 2);
        verify(wrongBookMapper).resetFailStreak(7L, 101L);
        verify(wrongBookMapper).resetFailStreak(7L, 102L);
        verify(wrongBookMapper).resetFailStreak(7L, 103L);
        verify(weakPointService, times(3)).recordWeakPoint(any(), any(), any());
        verify(wrongBookMapper, times(3)).resetFailStreak(any(), any());
    }

    @Test
    void batchDismiss_emptyOrNullReturnZeroSafely() {
        assertEquals(0, batchSupport.batchDismiss(7L, null));
        assertEquals(0, batchSupport.batchDismiss(7L, Collections.<Long>emptyList()));
        assertEquals(0, batchSupport.batchDismiss(7L, Collections.singletonList(null)));
        verify(weakPointService, never()).recordWeakPoint(any(), any(), any());
        verify(wrongBookMapper, never()).resetFailStreak(any(), any());
    }

    @Test
    void batchDismiss_exceeding100ThrowsBusinessException() {
        List<Long> ids = new ArrayList<Long>();
        for (long i = 1; i <= 101; i++) {
            ids.add(i);
        }
        assertThrows(BusinessException.class, () -> batchSupport.batchDismiss(7L, ids));
        verify(weakPointService, never()).recordWeakPoint(any(), any(), any());
        verify(wrongBookMapper, never()).resetFailStreak(any(), any());
    }

    @Test
    void exportMarkdown_containsFrontBackAndFailStreak() {
        Page<WrongCardVO> page = new Page<WrongCardVO>(1, 500);
        page.setRecords(Arrays.asList(
                wrongCard(1L, "数据结构", "什么是 BST？", "二叉排序树", 3),
                wrongCard(2L, "计算机网络", "TCP 三次握手", "SYN/SYN-ACK/ACK", 1)));
        when(wrongBookMapper.selectWrongCards(any(), any(), any(), any(), any())).thenReturn(page);

        WrongBookExportVO vo = batchSupport.exportMarkdown(7L, null);

        assertTrue(vo.getFileName().endsWith(".md"));
        assertTrue(vo.getMimeType().contains("text/markdown"));
        assertEquals(2, vo.getCardCount());
        assertTrue(vo.getContent().contains("错题本复盘清单"));
        assertTrue(vo.getContent().contains("[数据结构] 什么是 BST？"));
        assertTrue(vo.getContent().contains("参考答案：二叉排序树"));
        assertTrue(vo.getContent().contains("连续不熟次数：3"));
        assertTrue(vo.getContent().contains("[计算机网络] TCP 三次握手"));
        assertTrue(vo.getContent().contains("参考答案：SYN/SYN-ACK/ACK"));
        assertTrue(vo.getContent().contains("连续不熟次数：1"));
        assertTrue(WrongBookMarkdownBuilder.build(null, null).contains("当前错题本为空"));
    }

    @Test
    void updateRemark_acceptsExactly200Characters() {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < 200; i++) {
            sb.append('A');
        }
        String remark = sb.toString();
        BizUserFavorite favorite = new BizUserFavorite();
        favorite.setId(9L);
        favorite.setUserId(7L);
        favorite.setCardId(100L);
        when(favoriteMapper.selectOne(any(LambdaQueryWrapper.class))).thenReturn(favorite);

        favoriteService.updateRemark(7L, 100L, remark);

        ArgumentCaptor<BizUserFavorite> captor = ArgumentCaptor.forClass(BizUserFavorite.class);
        verify(favoriteMapper).updateById(captor.capture());
        assertEquals(remark, captor.getValue().getRemark());
    }

    @Test
    void updateRemark_rejectsOver200Characters() {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < 201; i++) {
            sb.append('B');
        }
        assertThrows(BusinessException.class,
                () -> favoriteService.updateRemark(7L, 100L, sb.toString()));
        verify(favoriteMapper, never()).updateById(any());
    }

    @Test
    void updateRemark_rejectsOtherUsersFavoriteRecord() {
        when(favoriteMapper.selectOne(any(LambdaQueryWrapper.class))).thenReturn(null);

        assertThrows(BusinessException.class, () -> favoriteService.updateRemark(7L, 100L, "记忆锚点"));
        verify(favoriteMapper, never()).updateById(any());
    }

    @Test
    void updateRemark_allowsClearingRemark() {
        BizUserFavorite favorite = new BizUserFavorite();
        favorite.setId(9L);
        favorite.setUserId(7L);
        favorite.setCardId(100L);
        favorite.setRemark("旧备注");
        when(favoriteMapper.selectOne(any(LambdaQueryWrapper.class))).thenReturn(favorite);

        favoriteService.updateRemark(7L, 100L, "   ");

        ArgumentCaptor<BizUserFavorite> captor = ArgumentCaptor.forClass(BizUserFavorite.class);
        verify(favoriteMapper).updateById(captor.capture());
        assertEquals("", captor.getValue().getRemark());
        assertFalse("旧备注".equals(captor.getValue().getRemark()));
    }
}
