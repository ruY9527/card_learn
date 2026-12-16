package com.card.learn.module.learning;

import com.card.learn.common.exception.BusinessException;
import com.card.learn.module.content.model.entity.BizCard;
import com.card.learn.module.content.service.IBizCardService;
import com.card.learn.module.content.service.IBizChapterService;
import com.card.learn.module.content.service.IBizSubjectService;
import com.card.learn.module.learning.mapper.BizOfflineSyncLogMapper;
import com.card.learn.module.learning.mapper.BizUserProgressMapper;
import com.card.learn.module.learning.model.dto.OfflineReviewEventDTO;
import com.card.learn.module.learning.model.dto.OfflineSyncPushDTO;
import com.card.learn.module.learning.model.dto.SimpleReviewDTO;
import com.card.learn.module.learning.model.entity.BizOfflineSyncLog;
import com.card.learn.module.learning.model.vo.OfflineSyncPushResultVO;
import com.card.learn.module.learning.service.ILearningService;
import com.card.learn.module.learning.service.IUserDeckService;
import com.card.learn.module.learning.service.impl.OfflineSyncServiceImpl;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * v1.8 离线增量同步核心单元测试
 */
class OfflineSyncServiceTest {

    @Test
    void clampReviewedAtProtectsAgainstClockSkew() {
        LocalDateTime now = LocalDateTime.of(2026, 12, 16, 18, 0, 0);
        // 未来超 10 分钟 -> 钳位至当前服务端时间
        assertEquals(now, OfflineSyncServiceImpl.clampReviewedAt(now.plusHours(3), now));
        // 过去超 90 天 -> 钳位至 90 天前
        assertEquals(now.minusDays(90), OfflineSyncServiceImpl.clampReviewedAt(now.minusDays(120), now));
        // 正常时间原样保留
        LocalDateTime normal = now.minusHours(2);
        assertEquals(normal, OfflineSyncServiceImpl.clampReviewedAt(normal, now));
    }

    @Test
    void resolveStatusMapsQualityConsistently() {
        assertEquals(0, OfflineSyncServiceImpl.resolveStatus(null, 1));
        assertEquals(1, OfflineSyncServiceImpl.resolveStatus(null, 3));
        assertEquals(2, OfflineSyncServiceImpl.resolveStatus(null, 5));
        assertEquals(1, OfflineSyncServiceImpl.resolveStatus(1, 5));
    }

    @Test
    void pushEventsRejectsOverMaxBatchAndHandlesIdempotencyAndIsolation() {
        IBizCardService cardService = Mockito.mock(IBizCardService.class);
        IBizSubjectService subjectService = Mockito.mock(IBizSubjectService.class);
        IBizChapterService chapterService = Mockito.mock(IBizChapterService.class);
        IUserDeckService deckService = Mockito.mock(IUserDeckService.class);
        ILearningService learningService = Mockito.mock(ILearningService.class);
        BizUserProgressMapper progressMapper = Mockito.mock(BizUserProgressMapper.class);
        BizOfflineSyncLogMapper syncLogMapper = Mockito.mock(BizOfflineSyncLogMapper.class);

        OfflineSyncServiceImpl service = new OfflineSyncServiceImpl(
                cardService, subjectService, chapterService, deckService, learningService, progressMapper, syncLogMapper);

        // 超过 200 条上限直接拒绝
        OfflineSyncPushDTO overBatch = new OfflineSyncPushDTO();
        List<OfflineReviewEventDTO> tooMany = new ArrayList<OfflineReviewEventDTO>();
        for (int i = 0; i < 201; i++) {
            tooMany.add(new OfflineReviewEventDTO());
        }
        overBatch.setEvents(tooMany);
        assertThrows(BusinessException.class, () -> service.pushEvents(10L, overBatch));

        // 混合批次：1 条有效、1 条重复幂等跳过、1 条 quality 非法隔离失败
        OfflineReviewEventDTO valid = new OfflineReviewEventDTO();
        valid.setClientEventId("evt-ok-1");
        valid.setCardId(100L);
        valid.setQuality(4);
        valid.setReviewedAt("2026-12-16 12:00:00");

        OfflineReviewEventDTO dup = new OfflineReviewEventDTO();
        dup.setClientEventId("evt-dup-2");
        dup.setCardId(100L);
        dup.setQuality(5);
        dup.setReviewedAt("2026-12-16 12:05:00");

        OfflineReviewEventDTO invalid = new OfflineReviewEventDTO();
        invalid.setClientEventId("evt-bad-3");
        invalid.setCardId(100L);
        invalid.setQuality(9);
        invalid.setReviewedAt("2026-12-16 12:10:00");

        when(syncLogMapper.selectCount(any())).thenReturn(0L, 1L);
        BizCard mockCard = new BizCard();
        mockCard.setCardId(100L);
        when(cardService.getById(100L)).thenReturn(mockCard);
        when(progressMapper.selectList(any())).thenReturn(Collections.emptyList());

        OfflineSyncPushDTO batch = new OfflineSyncPushDTO();
        List<OfflineReviewEventDTO> events = new ArrayList<OfflineReviewEventDTO>();
        events.add(valid);
        events.add(dup);
        events.add(invalid);
        batch.setEvents(events);

        OfflineSyncPushResultVO res = service.pushEvents(10L, batch);
        assertEquals(1, res.getAccepted().intValue());
        assertEquals(1, res.getDuplicateSkipped().intValue());
        assertEquals(1, res.getFailedCount().intValue());
        assertTrue(res.getFailedEventIds().contains("evt-bad-3"));
        verify(syncLogMapper, times(1)).insert(any(BizOfflineSyncLog.class));
        verify(learningService, times(1)).submitSimpleReview(any(SimpleReviewDTO.class));
    }
}
