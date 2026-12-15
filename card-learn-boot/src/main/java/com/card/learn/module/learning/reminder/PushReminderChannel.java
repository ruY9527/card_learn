package com.card.learn.module.learning.reminder;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.card.learn.module.learning.mapper.BizUserDeviceMapper;
import com.card.learn.module.learning.model.entity.BizUserDevice;
import com.card.learn.module.learning.model.entity.BizUserLearningProfile;
import com.card.learn.module.system.service.ISysConfigService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * 推送通道（扩展实现）：查询 push_enabled='1' 的设备，预留 APNs/FCM/厂商推送 Hook；
 * 未配置推送密钥时安全跳过并记 Debug 日志。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class PushReminderChannel implements ReminderChannel {

    public static final String CHANNEL = "PUSH";

    /** 推送密钥配置键（sys_config） */
    public static final String KEY_PUSH_API_KEY = "push.api_key";

    private static final int SWITCH_ON = 1;
    private static final String PUSH_ENABLED = "1";

    private final BizUserDeviceMapper deviceMapper;

    private final ISysConfigService sysConfigService;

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

        String apiKey = sysConfigService.getConfigValue(KEY_PUSH_API_KEY);
        if (apiKey == null || apiKey.trim().isEmpty()) {
            context.markFailure("推送密钥未配置，已跳过");
            log.debug("推送通道跳过：未配置推送密钥 userId={} 设备数={}", context.getUserId(), devices.size());
            return false;
        }

        // 预留 APNs / FCM / 厂商推送 SDK Hook：当前版本未接入具体推送通道，安全跳过
        context.markFailure("推送通道尚未接入");
        log.debug("推送通道跳过：APNs/FCM 推送 Hook 未接入 userId={} 设备数={}", context.getUserId(), devices.size());
        return false;
    }
}
