package com.card.learn.module.learning.reminder;

import com.card.learn.module.learning.mapper.BizReviewReminderLogMapper;
import com.card.learn.module.learning.mapper.BizUserLearningProfileMapper;
import com.card.learn.module.learning.model.entity.BizReviewReminderLog;
import com.card.learn.module.learning.model.entity.BizUserLearningProfile;
import com.card.learn.module.learning.model.vo.SmartReviewCardVO;
import com.card.learn.module.learning.model.vo.SmartReviewQueueVO;
import com.card.learn.module.learning.service.SmartReviewService;
import com.card.learn.module.system.service.ISysConfigService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * 智能复习提醒定时调度器：每小时整点触发，受 sys_config.smart_review.reminder_enabled 控制。
 * 筛选 reminder_enabled=1 且 reminder_hour==当前小时且不在免打扰时段的用户，
 * 按渠道幂等防重（biz_review_reminder_log），仅当当日待复习卡数 > 0 时发送并落表。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ReviewReminderScheduler {

    public static final String KEY_REMINDER_ENABLED = "smart_review.reminder_enabled";

    private static final int TOP_CARD_LIMIT = 3;
    private static final int ERROR_MSG_MAX_LENGTH = 250;
    private static final int HOURS_PER_DAY = 24;
    private static final int STATUS_SUCCESS = 1;
    private static final int STATUS_FAILED = 0;

    private final ISysConfigService sysConfigService;

    private final BizUserLearningProfileMapper profileMapper;

    private final BizReviewReminderLogMapper reminderLogMapper;

    private final SmartReviewService smartReviewService;

    private final List<ReminderChannel> channels;

    /**
     * 每小时整点触发
     */
    @Scheduled(cron = "0 0 * * * ?")
    public void remindHourly() {
        remind(LocalDateTime.now());
    }

    /**
     * 调度入口（可注入指定时间便于测试）
     */
    public void remind(LocalDateTime now) {
        LocalDateTime current = now == null ? LocalDateTime.now() : now;
        if (!isReminderTaskEnabled()) {
            log.debug("智能复习提醒总开关关闭，跳过本轮调度");
            return;
        }
        int currentHour = current.getHour();
        LocalDate today = current.toLocalDate();
        List<BizUserLearningProfile> candidates = profileMapper.selectByReminderHour(Integer.valueOf(currentHour));
        if (candidates == null || candidates.isEmpty()) {
            return;
        }
        int sentCount = 0;
        for (BizUserLearningProfile profile : candidates) {
            sentCount += processUser(profile, today, currentHour);
        }
        log.info("智能复习提醒调度完成：小时={} 候选用户={} 实际发送次数={}",
                currentHour, candidates.size(), sentCount);
    }

    /**
     * 判断小时是否落在免打扰时段（支持 23->7 跨零点）
     */
    public static boolean isInQuietHours(int hour, Integer quietStart, Integer quietEnd) {
        if (quietStart == null || quietEnd == null) {
            return false;
        }
        int start = quietStart.intValue();
        int end = quietEnd.intValue();
        if (start < 0 || start >= HOURS_PER_DAY || end < 0 || end >= HOURS_PER_DAY || start == end) {
            return false;
        }
        if (start < end) {
            return hour >= start && hour < end;
        }
        return hour >= start || hour < end;
    }

    private boolean isReminderTaskEnabled() {
        String value = sysConfigService.getConfigValue(KEY_REMINDER_ENABLED);
        return value != null && "true".equalsIgnoreCase(value.trim());
    }

    private int processUser(BizUserLearningProfile profile, LocalDate today, int currentHour) {
        if (profile == null || profile.getUserId() == null) {
            return 0;
        }
        if (isInQuietHours(currentHour, profile.getQuietHourStart(), profile.getQuietHourEnd())) {
            log.debug("处于免打扰时段，跳过用户 userId={} hour={}", profile.getUserId(), currentHour);
            return 0;
        }
        Long userId = profile.getUserId();
        SmartReviewQueueVO queue = smartReviewService.getQueue(userId);
        if (queue == null || queue.getTotalDueCount() == null || queue.getTotalDueCount().intValue() <= 0) {
            return 0;
        }
        int dueCount = queue.getTotalDueCount().intValue();
        List<SmartReviewCardVO> topCards = pickTopCards(queue.getRecommendedCards());

        int sentCount = 0;
        for (ReminderChannel channel : channels) {
            if (channel == null || !channel.isEnabled(profile)) {
                continue;
            }
            String channelName = channel.getChannel();
            if (hasSentLog(userId, today, channelName)) {
                log.debug("提醒渠道当日已发送，幂等跳过 userId={} channel={}", userId, channelName);
                continue;
            }
            ReminderContext context = new ReminderContext(userId, today, Integer.valueOf(dueCount), topCards);
            boolean success;
            String errorMsg = null;
            try {
                success = channel.send(context);
                if (!success) {
                    errorMsg = context.getErrorMsg();
                }
            } catch (Exception e) {
                success = false;
                errorMsg = e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage();
                log.warn("复习提醒发送异常 userId={} channel={} error={}", userId, channelName, errorMsg);
            }
            saveReminderLog(userId, today, channelName, dueCount, success, errorMsg);
            sentCount++;
        }
        return sentCount;
    }

    private List<SmartReviewCardVO> pickTopCards(List<SmartReviewCardVO> recommendedCards) {
        List<SmartReviewCardVO> topCards = new ArrayList<>();
        if (recommendedCards == null) {
            return topCards;
        }
        int count = 0;
        for (SmartReviewCardVO card : recommendedCards) {
            if (card == null) {
                continue;
            }
            if (count >= TOP_CARD_LIMIT) {
                break;
            }
            topCards.add(card);
            count++;
        }
        return topCards;
    }

    private boolean hasSentLog(Long userId, LocalDate remindDate, String channel) {
        int count = reminderLogMapper.countByUserDateChannel(userId, remindDate, channel);
        return count > 0;
    }

    private void saveReminderLog(Long userId, LocalDate remindDate, String channel, int dueCount,
                                 boolean success, String errorMsg) {
        BizReviewReminderLog logEntity = new BizReviewReminderLog();
        logEntity.setUserId(userId);
        logEntity.setRemindDate(remindDate);
        logEntity.setChannel(channel);
        logEntity.setDueCount(Integer.valueOf(dueCount));
        logEntity.setStatus(Integer.valueOf(success ? STATUS_SUCCESS : STATUS_FAILED));
        logEntity.setErrorMsg(truncateError(errorMsg));
        logEntity.setCreateTime(LocalDateTime.now());
        try {
            reminderLogMapper.insert(logEntity);
        } catch (DuplicateKeyException e) {
            log.debug("提醒日志并发写入去重 userId={} channel={} date={}", userId, channel, remindDate);
        }
    }

    private String truncateError(String errorMsg) {
        if (errorMsg == null || errorMsg.trim().isEmpty()) {
            return null;
        }
        String trimmed = errorMsg.trim();
        if (trimmed.length() <= ERROR_MSG_MAX_LENGTH) {
            return trimmed;
        }
        return trimmed.substring(0, ERROR_MSG_MAX_LENGTH);
    }
}
