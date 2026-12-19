package com.card.learn.module.learning.reminder;

import com.card.learn.common.constant.PushProviderType;
import com.card.learn.module.learning.model.entity.BizUserDevice;
import com.card.learn.module.system.service.ISysConfigService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * 微信小程序订阅消息推送适配器（v2.1，未配置模板ID时安全跳过）
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class WechatSubscribePushAdapter implements PushProvider {

    public static final String KEY_TEMPLATE_ID = "push.wechat.template_id";

    private final ISysConfigService sysConfigService;

    @Override
    public PushProviderType getType() {
        return PushProviderType.WECHAT_MINI;
    }

    @Override
    public boolean send(ReminderContext context, List<BizUserDevice> devices) {
        String templateId = sysConfigService.getConfigValue(KEY_TEMPLATE_ID);
        if (templateId == null || templateId.trim().isEmpty()) {
            context.markFailure("微信订阅消息模板ID未配置，已跳过");
            log.debug("微信订阅消息跳过：未配置 {} userId={}", KEY_TEMPLATE_ID, context.getUserId());
            return false;
        }
        // 生产环境对接微信 cgi-bin/message/subscribe/send，当前无微信秘钥时安全记录并返回false
        log.info("微信订阅消息已就绪 templateId={} userId={} 设备数={}",
                templateId.trim(), context.getUserId(), devices.size());
        context.markFailure("微信订阅消息 access_token 凭证未配置");
        return false;
    }
}
