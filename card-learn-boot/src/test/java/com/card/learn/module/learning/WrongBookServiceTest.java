package com.card.learn.module.learning;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.card.learn.module.learning.mapper.WrongBookMapper;
import com.card.learn.module.learning.model.vo.SubjectWrongCountVO;
import com.card.learn.module.learning.model.vo.WrongBookSummaryVO;
import com.card.learn.module.learning.model.vo.WrongCardVO;
import com.card.learn.module.learning.service.IWeakPointService;
import com.card.learn.module.learning.service.impl.WrongBookServiceImpl;
import com.card.learn.module.learning.wrongbook.WrongBookBatchSupport;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Arrays;
import java.util.Collections;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 自动错题本服务单元测试：动态归集统计、列表 Cloze 摘要、掌握后移出。
 */
@ExtendWith(MockitoExtension.class)
class WrongBookServiceTest {

    @Mock
    private WrongBookMapper wrongBookMapper;

    @Mock
    private IWeakPointService weakPointService;

    @Mock
    private WrongBookBatchSupport wrongBookBatchSupport;

    private WrongBookServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new WrongBookServiceImpl(wrongBookMapper, weakPointService, wrongBookBatchSupport);
    }

    private SubjectWrongCountVO subjectCount(long id, String name, int count) {
        SubjectWrongCountVO vo = new SubjectWrongCountVO();
        vo.setSubjectId(id);
        vo.setSubjectName(name);
        vo.setCount(count);
        return vo;
    }

    @Test
    void summary_aggregatesDynamicCounts() {
        when(wrongBookMapper.countWrongCards(7L)).thenReturn(12);
        when(wrongBookMapper.countDismissedToday(7L)).thenReturn(3);
        when(wrongBookMapper.selectSubjectCounts(7L)).thenReturn(Arrays.asList(
                subjectCount(1L, "数据结构", 8), subjectCount(2L, "计算机网络", 4)));

        WrongBookSummaryVO vo = service.summary(7L);

        assertEquals(12, vo.getTotalCount());
        assertEquals(3, vo.getTodayDismissed());
        assertEquals(2, vo.getSubjectCounts().size());
        assertEquals(8, vo.getSubjectCounts().get(0).getCount());
    }

    @Test
    void list_fillsClozeCountFromFrontContent() {
        WrongCardVO card = new WrongCardVO();
        card.setCardId(100L);
        card.setFrontContent("TCP 是 {{c1::传输控制协议}}");
        Page<WrongCardVO> page = new Page<WrongCardVO>(1, 20);
        page.setRecords(Collections.singletonList(card));
        when(wrongBookMapper.selectWrongCards(any(), anyLong(), any(), any(), any()))
                .thenReturn(page);

        Page<WrongCardVO> result = service.list(7L, null, null, "failStreak", 1, 20);

        assertEquals(1, result.getRecords().size());
        assertEquals(1, result.getRecords().get(0).getClozeCount().intValue());
    }

    @Test
    void dismiss_clearsWeakPointAndResetsFailStreak() {
        service.dismiss(7L, 100L);

        // status=2 触发薄弱点清除
        verify(weakPointService).recordWeakPoint(7L, 100L, 2);
        verify(wrongBookMapper).resetFailStreak(7L, 100L);
    }
}
