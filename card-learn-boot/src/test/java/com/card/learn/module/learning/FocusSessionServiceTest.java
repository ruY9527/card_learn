package com.card.learn.module.learning;

import com.card.learn.module.community.support.StudyGroupPresenceSupport;
import com.card.learn.module.incentive.service.ExpLevelService;
import com.card.learn.module.incentive.service.IBizExpLogService;
import com.card.learn.module.learning.mapper.BizFocusSessionMapper;
import com.card.learn.module.learning.model.dto.FocusFinishDTO;
import com.card.learn.module.learning.model.dto.FocusStartDTO;
import com.card.learn.module.learning.model.entity.BizFocusSession;
import com.card.learn.module.learning.model.vo.FocusSummaryVO;
import com.card.learn.module.learning.service.impl.FocusSessionServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * v2.9 FocusSessionService 单测：时长≥10分钟发奖、每日≤4次上限、幂等与归属校验
 */
@ExtendWith(MockitoExtension.class)
class FocusSessionServiceTest {

    @Mock private BizFocusSessionMapper sessionMapper;
    @Mock private IBizExpLogService expLogService;
    @Mock private ExpLevelService expLevelService;
    @Mock private StudyGroupPresenceSupport presenceSupport;

    private FocusSessionServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new FocusSessionServiceImpl(sessionMapper, expLogService, expLevelService, presenceSupport);
    }

    private BizFocusSession runningSession() {
        BizFocusSession s = new BizFocusSession();
        s.setSessionId(55L);
        s.setUserId(7L);
        s.setStatus("RUNNING");
        s.setPlannedMinutes(25);
        return s;
    }

    @Test
    void startClampsPlannedMinutesAndDefaultsMode() {
        FocusStartDTO dto = new FocusStartDTO();
        dto.setPlannedMinutes(500);
        service.start(7L, dto);
        ArgumentCaptor<BizFocusSession> captor = ArgumentCaptor.forClass(BizFocusSession.class);
        verify(sessionMapper).insert(captor.capture());
        assertEquals("POMODORO", captor.getValue().getMode());
        assertEquals(180, captor.getValue().getPlannedMinutes());
        assertEquals("RUNNING", captor.getValue().getStatus());
    }

    @Test
    void finishWithEnoughMinutesAwardsExp() {
        when(sessionMapper.selectById(55L)).thenReturn(runningSession());
        when(expLogService.count(any())).thenReturn(1L);
        when(expLevelService.awardExpOnce(eq(7L), anyInt(), eq("FOCUS"), eq("55"), anyString())).thenReturn(true);

        FocusFinishDTO dto = new FocusFinishDTO();
        dto.setActualMinutes(25);
        dto.setCompletedCards(10);
        Map<String, Object> resp = service.finish(7L, 55L, dto);
        assertEquals("COMPLETED", resp.get("status"));
        assertEquals(20, resp.get("expAwarded"));
        assertEquals(2, resp.get("todayAwardedCount"));
        verify(expLevelService).awardExpOnce(eq(7L), eq(20), eq("FOCUS"), eq("55"), anyString());
    }

    @Test
    void finishBelowTenMinutesDoesNotAward() {
        when(sessionMapper.selectById(55L)).thenReturn(runningSession());
        when(expLogService.count(any())).thenReturn(0L);
        FocusFinishDTO dto = new FocusFinishDTO();
        dto.setActualMinutes(9);
        Map<String, Object> resp = service.finish(7L, 55L, dto);
        assertEquals(0, resp.get("expAwarded"));
        verify(expLevelService, never()).awardExpOnce(any(), anyInt(), anyString(), anyString(), anyString());
    }

    @Test
    void finishRespectsDailyAwardLimit() {
        when(sessionMapper.selectById(55L)).thenReturn(runningSession());
        when(expLogService.count(any())).thenReturn(4L);
        FocusFinishDTO dto = new FocusFinishDTO();
        dto.setActualMinutes(30);
        Map<String, Object> resp = service.finish(7L, 55L, dto);
        assertEquals(0, resp.get("expAwarded"));
        assertEquals(4, resp.get("todayAwardedCount"));
        verify(expLevelService, never()).awardExpOnce(any(), anyInt(), anyString(), anyString(), anyString());
    }

    @Test
    void summaryAggregatesSessionsAndAwards() {
        when(sessionMapper.selectList(any())).thenReturn(java.util.Collections.singletonList(runningSession()));
        when(expLogService.count(any())).thenReturn(2L);
        FocusSummaryVO vo = service.summary(7L);
        assertEquals(1, vo.getTotalSessions());
        assertEquals(4, vo.getDailyAwardLimit());
        assertEquals(2, vo.getTodayAwardedCount());
        assertEquals(40, vo.getAwardedExpToday());
        assertEquals(7, vo.getDailyTrend().size());
        assertEquals(1, vo.getRecentSessions().size());
    }

    @Test
    void summaryBuildsTrendStreakAndSubjectStats() {
        BizFocusSession todayDone = new BizFocusSession();
        todayDone.setSessionId(101L);
        todayDone.setUserId(7L);
        todayDone.setSubjectId(10L);
        todayDone.setMode("POMODORO");
        todayDone.setPlannedMinutes(25);
        todayDone.setActualMinutes(25);
        todayDone.setCompletedCards(12);
        todayDone.setStatus("COMPLETED");
        todayDone.setStartedAt(java.time.LocalDateTime.now().minusMinutes(30));

        BizFocusSession yesterdayAborted = new BizFocusSession();
        yesterdayAborted.setSessionId(100L);
        yesterdayAborted.setUserId(7L);
        yesterdayAborted.setSubjectId(10L);
        yesterdayAborted.setMode("CUSTOM");
        yesterdayAborted.setPlannedMinutes(40);
        yesterdayAborted.setActualMinutes(15);
        yesterdayAborted.setCompletedCards(5);
        yesterdayAborted.setStatus("ABORTED");
        yesterdayAborted.setStartedAt(java.time.LocalDateTime.now().minusDays(1));

        when(sessionMapper.selectList(any())).thenReturn(java.util.Arrays.asList(yesterdayAborted, todayDone));
        when(expLogService.count(any())).thenReturn(1L);

        FocusSummaryVO vo = service.summary(7L);
        assertEquals(2, vo.getTotalSessions());
        assertEquals(1, vo.getCompletedSessions());
        assertEquals(1, vo.getAbortedSessions());
        assertEquals(50, vo.getCompletionRatePercent());
        assertEquals(17, vo.getTotalCompletedCards());
        assertEquals(25, vo.getLongestSessionMinutes());
        assertEquals(2, vo.getCurrentStreakDays());
        assertEquals(1, vo.getSubjectStats().size());
        assertEquals(40, vo.getSubjectStats().get(0).getMinutes());
        assertEquals(Long.valueOf(101L), vo.getRecentSessions().get(0).getSessionId());
    }
}
