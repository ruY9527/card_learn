package com.card.learn.module.learning.reminder;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.card.learn.common.constant.PushProviderType;
import com.card.learn.module.learning.mapper.BizUserDeviceMapper;
import com.card.learn.module.learning.model.entity.BizUserDevice;
import com.card.learn.module.learning.model.entity.BizUserLearningProfile;
import com.card.learn.module.system.service.ISysConfigService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * 推送通道（v2.1 升级为可插拔 PushProvider 适配器架构）。
 * 支持 NONE（安全跳过）、WECHAT_MINI（微信订阅消息）、WEBHOOK（通用推送网关）。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class PushReminderChannel implements ReminderChannel {

    public static final String CHANNEL = "PUSH";
    public static final String KEY_PUSH_PROVIDER = "push.provider";
    public static final String KEY_PUSH_API_KEY = "push.api_key";

    private static final int SWITCH_ON = 1;
    private static final String PUSH_ENABLED = "1";

    private final BizUserDeviceMapper deviceMapper;
    private final ISysConfigService sysConfigService;
    private final List<PushProvider> pushProviders;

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
        if (context == null || context.getUserId() == null) {
            return false;
        }
        List<BizUserDevice> devices = deviceMapper.selectList(new LambdaQueryWrapper<BizUserDevice>()
                .eq(BizUserDevice::getUserId, context.getUserId())
                .eq(BizUserDevice::getPushEnabled, PUSH_ENABLED));
        if (devices == null || devices.isEmpty()) {
            context.markFailure("无可用推送设备");
            log.debug("推送通道跳过：无可用设备 userId={}", context.getUserId());
            return false;
        }

        PushProviderType providerType = PushProviderType.fromCode(sysConfigService.getConfigValue(KEY_PUSH_PROVIDER));
        if (providerType == PushProviderType.NONE) {
            context.markFailure("推送通道未启用，已跳过");
            log.debug("推送通道跳过：provider=NONE userId={} 设备数={}", context.getUserId(), devices.size());
            return false;
        }

        if (pushProviders != null) {
            for (PushProvider provider : pushProviders) {
                if (provider.getType() == providerType) {
                    return provider.send(context, devices);
                }
            }
        }
        context.markFailure("未找到匹配的推送适配器: " + providerType.getCode());
        return false;
    }
}
