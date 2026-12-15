package com.card.learn.module.learning;

import com.card.learn.module.learning.mapper.BizReviewReminderLogMapper;
import com.card.learn.module.learning.mapper.BizUserLearningProfileMapper;
import com.card.learn.module.learning.model.entity.BizReviewReminderLog;
import com.card.learn.module.learning.model.entity.BizUserLearningProfile;
import com.card.learn.module.learning.model.vo.SmartReviewCardVO;
import com.card.learn.module.learning.model.vo.SmartReviewQueueVO;
import com.card.learn.module.learning.reminder.ReminderChannel;
import com.card.learn.module.learning.reminder.ReminderContext;
import com.card.learn.module.learning.reminder.ReviewReminderScheduler;
import com.card.learn.module.learning.service.SmartReviewService;
import com.card.learn.module.system.service.ISysConfigService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * 复习提醒调度器单元测试：
 * 覆盖总开关、免打扰时段跳过、无待复习卡不打扰、幂等防重、多渠道发送与失败落表。
 */
@ExtendWith(MockitoExtension.class)
class ReviewReminderSchedulerTest {

    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 15, 20, 0, 0);
    private static final LocalDate TODAY = LocalDate.of(2026, 12, 15);

    @Mock
    private ISysConfigService sysConfigService;

    @Mock
    private BizUserLearningProfileMapper profileMapper;

    @Mock
    private BizReviewReminderLogMapper reminderLogMapper;

    @Mock
    private SmartReviewService smartReviewService;

    @Mock
    private ReminderChannel inAppChannel;

    @Mock
    private ReminderChannel emailChannel;

    private ReviewReminderScheduler scheduler;

    @BeforeEach
    void setUp() {
        List<ReminderChannel> channels = Arrays.asList(inAppChannel, emailChannel);
        scheduler = new ReviewReminderScheduler(sysConfigService, profileMapper, reminderLogMapper,
                smartReviewService, channels);
    }

    private BizUserLearningProfile buildProfile(Long userId, int emailEnabled) {
        BizUserLearningProfile profile = new BizUserLearningProfile();
        profile.setUserId(userId);
        profile.setReminderEnabled(1);
        profile.setReminderHour(20);
        profile.setQuietHourStart(23);
        profile.setQuietHourEnd(7);
        profile.setEmailReminderEnabled(emailEnabled);
        profile.setPushReminderEnabled(1);
        return profile;
    }

    private SmartReviewQueueVO buildQueue(int dueCount) {
        SmartReviewQueueVO queue = new SmartReviewQueueVO();
        queue.setTotalDueCount(dueCount);
        queue.setDailyCap(30);
        queue.setOverloadCount(Math.max(0, dueCount - 30));
        List<SmartReviewCardVO> cards = new ArrayList<>();
        for (int i = 1; i <= Math.min(dueCount, 5); i++) {
            SmartReviewCardVO card = new SmartReviewCardVO();
            card.setCardId(Long.valueOf(i));
            card.setFrontContent("card-" + i);
            card.setRiskLevel(i <= 2 ? "HIGH" : "MEDIUM");
            cards.add(card);
        }
        queue.setRecommendedCards(cards);
        return queue;
    }

    @Test
    void reminderDisabled_skipsEntireRound() {
        when(sysConfigService.getConfigValue(ReviewReminderScheduler.KEY_REMINDER_ENABLED)).thenReturn("false");

        scheduler.remind(NOW);

        verifyNoInteractions(profileMapper, smartReviewService, inAppChannel, emailChannel, reminderLogMapper);
    }

    @Test
    void quietHours_skipsUserWithoutSendingOrLogging() {
        LocalDateTime night = LocalDateTime.of(2026, 12, 15, 23, 0, 0);
        when(sysConfigService.getConfigValue(ReviewReminderScheduler.KEY_REMINDER_ENABLED)).thenReturn("true");
        BizUserLearningProfile profile = buildProfile(1L, 0);
        profile.setReminderHour(23);
        when(profileMapper.selectByReminderHour(23)).thenReturn(Collections.singletonList(profile));

        scheduler.remind(night);

        verifyNoInteractions(smartReviewService, inAppChannel, emailChannel, reminderLogMapper);
    }

    @Test
    void quietHours_boundariesSupportWrapAround() {
        // 23 -> 7 跨零点
        assertTrue(ReviewReminderScheduler.isInQuietHours(23, 23, 7));
        assertTrue(ReviewReminderScheduler.isInQuietHours(0, 23, 7));
        assertTrue(ReviewReminderScheduler.isInQuietHours(6, 23, 7));
        assertFalse(ReviewReminderScheduler.isInQuietHours(7, 23, 7));
        assertFalse(ReviewReminderScheduler.isInQuietHours(20, 23, 7));
        // 12 -> 14 当日区间
        assertTrue(ReviewReminderScheduler.isInQuietHours(12, 12, 14));
        assertTrue(ReviewReminderScheduler.isInQuietHours(13, 12, 14));
        assertFalse(ReviewReminderScheduler.isInQuietHours(14, 12, 14));
        // 缺省或起止相同不算免打扰
        assertFalse(ReviewReminderScheduler.isInQuietHours(20, null, 7));
        assertFalse(ReviewReminderScheduler.isInQuietHours(20, 20, 20));
    }

    @Test
    void noDueCards_doesNotNotifyOrLog() {
        when(sysConfigService.getConfigValue(ReviewReminderScheduler.KEY_REMINDER_ENABLED)).thenReturn("true");
        BizUserLearningProfile profile = buildProfile(1L, 1);
        when(profileMapper.selectByReminderHour(20)).thenReturn(Collections.singletonList(profile));
        when(smartReviewService.getQueue(1L)).thenReturn(buildQueue(0));

        scheduler.remind(NOW);

        verifyNoInteractions(inAppChannel, emailChannel, reminderLogMapper);
    }

    @Test
    void alreadySentToday_skipsDuplicateChannel() {
        when(sysConfigService.getConfigValue(ReviewReminderScheduler.KEY_REMINDER_ENABLED)).thenReturn("true");
        BizUserLearningProfile profile = buildProfile(1L, 0);
        when(profileMapper.selectByReminderHour(20)).thenReturn(Collections.singletonList(profile));
        when(smartReviewService.getQueue(1L)).thenReturn(buildQueue(5));
        when(inAppChannel.isEnabled(profile)).thenReturn(true);
        when(inAppChannel.getChannel()).thenReturn("IN_APP");
        when(reminderLogMapper.countByUserDateChannel(1L, TODAY, "IN_APP")).thenReturn(1);

        scheduler.remind(NOW);

        verify(inAppChannel, never()).send(any(ReminderContext.class));
        verify(reminderLogMapper, never()).insert(any(BizReviewReminderLog.class));
    }

    @Test
    void happyPath_sendsInAppNotificationAndWritesSuccessLog() {
        when(sysConfigService.getConfigValue(ReviewReminderScheduler.KEY_REMINDER_ENABLED)).thenReturn("true");
        BizUserLearningProfile profile = buildProfile(1L, 0);
        when(profileMapper.selectByReminderHour(20)).thenReturn(Collections.singletonList(profile));
        when(smartReviewService.getQueue(1L)).thenReturn(buildQueue(5));
        when(inAppChannel.isEnabled(profile)).thenReturn(true);
        when(inAppChannel.getChannel()).thenReturn("IN_APP");
        when(inAppChannel.send(any(ReminderContext.class))).thenReturn(true);
        when(reminderLogMapper.countByUserDateChannel(1L, TODAY, "IN_APP")).thenReturn(0);

        scheduler.remind(NOW);

        ArgumentCaptor<ReminderContext> contextCaptor = ArgumentCaptor.forClass(ReminderContext.class);
        verify(inAppChannel, times(1)).send(contextCaptor.capture());
        ReminderContext context = contextCaptor.getValue();
        assertEquals(Long.valueOf(1L), context.getUserId());
        assertEquals(Integer.valueOf(5), context.getDueCount());
        assertEquals(TODAY, context.getRemindDate());
        // TOP 3 高优卡片截断
        assertEquals(3, context.getTopCards().size());

        ArgumentCaptor<BizReviewReminderLog> logCaptor = ArgumentCaptor.forClass(BizReviewReminderLog.class);
        verify(reminderLogMapper, times(1)).insert(logCaptor.capture());
        BizReviewReminderLog saved = logCaptor.getValue();
        assertEquals(Long.valueOf(1L), saved.getUserId());
        assertEquals(TODAY, saved.getRemindDate());
        assertEquals("IN_APP", saved.getChannel());
        assertEquals(Integer.valueOf(5), saved.getDueCount());
        assertEquals(Integer.valueOf(1), saved.getStatus());
        assertNull(saved.getErrorMsg());
    }

    @Test
    void emailChannel_sendsOnlyWhenPreferenceEnabled() {
        when(sysConfigService.getConfigValue(ReviewReminderScheduler.KEY_REMINDER_ENABLED)).thenReturn("true");
        BizUserLearningProfile profile = buildProfile(1L, 1);
        when(profileMapper.selectByReminderHour(20)).thenReturn(Collections.singletonList(profile));
        when(smartReviewService.getQueue(1L)).thenReturn(buildQueue(2));
        when(inAppChannel.isEnabled(profile)).thenReturn(false);
        when(emailChannel.isEnabled(profile)).thenReturn(true);
        when(emailChannel.getChannel()).thenReturn("EMAIL");
        when(emailChannel.send(any(ReminderContext.class))).thenReturn(true);
        when(reminderLogMapper.countByUserDateChannel(1L, TODAY, "EMAIL")).thenReturn(0);

        scheduler.remind(NOW);

        verify(inAppChannel, never()).send(any(ReminderContext.class));
        verify(emailChannel, times(1)).send(any(ReminderContext.class));
        ArgumentCaptor<BizReviewReminderLog> logCaptor = ArgumentCaptor.forClass(BizReviewReminderLog.class);
        verify(reminderLogMapper, times(1)).insert(logCaptor.capture());
        assertEquals("EMAIL", logCaptor.getValue().getChannel());
        assertEquals(Integer.valueOf(1), logCaptor.getValue().getStatus());
    }

    @Test
    void channelThrows_logsFailureAndContinuesToNextChannel() {
        when(sysConfigService.getConfigValue(ReviewReminderScheduler.KEY_REMINDER_ENABLED)).thenReturn("true");
        BizUserLearningProfile profile = buildProfile(1L, 1);
        when(profileMapper.selectByReminderHour(20)).thenReturn(Collections.singletonList(profile));
        when(smartReviewService.getQueue(1L)).thenReturn(buildQueue(3));
        when(inAppChannel.isEnabled(profile)).thenReturn(true);
        when(inAppChannel.getChannel()).thenReturn("IN_APP");
        when(inAppChannel.send(any(ReminderContext.class))).thenThrow(new IllegalStateException("in-app down"));
        when(emailChannel.isEnabled(profile)).thenReturn(true);
        when(emailChannel.getChannel()).thenReturn("EMAIL");
        when(emailChannel.send(any(ReminderContext.class))).thenReturn(true);
        lenient().when(reminderLogMapper.countByUserDateChannel(eq(1L), eq(TODAY), any(String.class))).thenReturn(0);

        scheduler.remind(NOW);

        verify(inAppChannel, times(1)).send(any(ReminderContext.class));
        verify(emailChannel, times(1)).send(any(ReminderContext.class));

        ArgumentCaptor<BizReviewReminderLog> logCaptor = ArgumentCaptor.forClass(BizReviewReminderLog.class);
        verify(reminderLogMapper, times(2)).insert(logCaptor.capture());
        BizReviewReminderLog inAppLog = null;
        BizReviewReminderLog emailLog = null;
        for (BizReviewReminderLog logItem : logCaptor.getAllValues()) {
            if ("IN_APP".equals(logItem.getChannel())) {
                inAppLog = logItem;
            } else if ("EMAIL".equals(logItem.getChannel())) {
                emailLog = logItem;
            }
        }
        assertEquals(Integer.valueOf(0), inAppLog.getStatus());
        assertTrue(inAppLog.getErrorMsg().contains("in-app down"));
        assertEquals(Integer.valueOf(1), emailLog.getStatus());
        assertNull(emailLog.getErrorMsg());
    }

    @Test
    void channelReturnsFalse_logsErrorMsgFromContext() {
        when(sysConfigService.getConfigValue(ReviewReminderScheduler.KEY_REMINDER_ENABLED)).thenReturn("true");
        BizUserLearningProfile profile = buildProfile(1L, 0);
        when(profileMapper.selectByReminderHour(20)).thenReturn(Collections.singletonList(profile));
        when(smartReviewService.getQueue(1L)).thenReturn(buildQueue(4));
        when(inAppChannel.isEnabled(profile)).thenReturn(true);
        when(inAppChannel.getChannel()).thenReturn("IN_APP");
        when(inAppChannel.send(any(ReminderContext.class))).thenAnswer(invocation -> {
            ReminderContext context = invocation.getArgument(0);
            context.markFailure("无可用设备");
            return Boolean.FALSE;
        });
        when(reminderLogMapper.countByUserDateChannel(1L, TODAY, "IN_APP")).thenReturn(0);

        scheduler.remind(NOW);

        ArgumentCaptor<BizReviewReminderLog> logCaptor = ArgumentCaptor.forClass(BizReviewReminderLog.class);
        verify(reminderLogMapper, times(1)).insert(logCaptor.capture());
        assertEquals(Integer.valueOf(0), logCaptor.getValue().getStatus());
        assertEquals("无可用设备", logCaptor.getValue().getErrorMsg());
    }
}
