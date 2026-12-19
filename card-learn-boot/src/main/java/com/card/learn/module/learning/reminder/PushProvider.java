package com.card.learn.module.learning.reminder;

import com.card.learn.common.constant.PushProviderType;
import com.card.learn.module.learning.model.entity.BizUserDevice;

import java.util.List;

/**
 * 可插拔推送通道适配器接口（v2.1）
 */
public interface PushProvider {

    PushProviderType getType();

    boolean send(ReminderContext context, List<BizUserDevice> devices);
}
