package com.card.learn.module.learning.reminder;

import com.card.learn.module.learning.model.entity.BizUserLearningProfile;

/**
 * 复习提醒通道策略接口
 */
public interface ReminderChannel {

    /**
     * 通道标识：IN_APP / EMAIL / PUSH
     */
    String getChannel();

    /**
     * 当前用户的提醒偏好是否开启该通道
     */
    boolean isEnabled(BizUserLearningProfile profile);

    /**
     * 发送提醒；未发送时可在 context 中回填原因
     */
    boolean send(ReminderContext context);
}
