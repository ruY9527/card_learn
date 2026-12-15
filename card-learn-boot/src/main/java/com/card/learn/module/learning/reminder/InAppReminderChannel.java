package com.card.learn.module.learning.reminder;

import com.card.learn.module.learning.algorithm.SmartReviewPriorityCalculator;
import com.card.learn.module.learning.mapper.BizUserNotificationMapper;
import com.card.learn.module.learning.model.entity.BizUserLearningProfile;
import com.card.learn.module.learning.model.entity.BizUserNotification;
import com.card.learn.module.learning.model.vo.SmartReviewCardVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 站内通知通道：写入 biz_user_notification 站内通知表。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class InAppReminderChannel implements ReminderChannel {

    public static final String CHANNEL = "IN_APP";

    public static final String TYPE_REVIEW_REMINDER = "REVIEW_REMINDER";

    private static final int SWITCH_ON = 1;

    private final BizUserNotificationMapper notificationMapper;

    @Override
    public String getChannel() {
        return CHANNEL;
    }

    @Override
    public boolean isEnabled(BizUserLearningProfile profile) {
        return profile != null && profile.getPushReminderEnabled() != null
                && profile.getPushReminderEnabled().intValue() == SWITCH_ON;
    }

    @Override
    public boolean send(ReminderContext context) {
        if (context == null || context.getUserId() == null
                || context.getDueCount() == null || context.getDueCount().intValue() <= 0) {
            return false;
        }
        int dueCount = context.getDueCount().intValue();
        int highRiskCount = 0;
        StringBuilder topCardIds = new StringBuilder();
        List<SmartReviewCardVO> topCards = context.getTopCards();
        if (topCards != null) {
            for (SmartReviewCardVO card : topCards) {
                if (card == null || card.getCardId() == null) {
                    continue;
                }
                if (topCardIds.length() > 0) {
                    topCardIds.append(",");
                }
                topCardIds.append(card.getCardId());
                if (SmartReviewPriorityCalculator.RISK_HIGH.equals(card.getRiskLevel())) {
                    highRiskCount++;
                }
            }
        }

        BizUserNotification notification = new BizUserNotification();
        notification.setUserId(context.getUserId());
        notification.setType(TYPE_REVIEW_REMINDER);
        notification.setTitle("今日有 " + dueCount + " 张卡片待复习");
        notification.setContent("根据遗忘曲线，今天有 " + dueCount + " 张卡片需要复习，其中高危 "
                + highRiskCount + " 张，点击开始智能复习。");
        notification.setExtraJson(buildExtraJson(dueCount, topCardIds.toString()));
        notification.setIsRead(Integer.valueOf(0));
        notification.setCreateTime(LocalDateTime.now());
        notificationMapper.insert(notification);
        return true;
    }

    private String buildExtraJson(int dueCount, String topCardIds) {
        return "{\"dueCount\":" + dueCount + ",\"topCardIds\":[" + topCardIds + "]}";
    }
}
