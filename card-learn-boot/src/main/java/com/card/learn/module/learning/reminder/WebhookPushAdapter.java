package com.card.learn.module.learning.reminder;

import com.card.learn.common.constant.PushProviderType;
import com.card.learn.module.learning.model.entity.BizUserDevice;
import com.card.learn.module.system.service.ISysConfigService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 通用 HTTP Webhook 推送适配器（v2.1，支持对接飞书/钉钉/企业微信/自建推送网关）
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class WebhookPushAdapter implements PushProvider {

    public static final String KEY_WEBHOOK_URL = "push.webhook.url";

    private final ISysConfigService sysConfigService;

    @Override
    public PushProviderType getType() {
        return PushProviderType.WEBHOOK;
    }

    @Override
    public boolean send(ReminderContext context, List<BizUserDevice> devices) {
        String url = sysConfigService.getConfigValue(KEY_WEBHOOK_URL);
        if (url == null || url.trim().isEmpty()) {
            context.markFailure("推送 Webhook URL 未配置，已跳过");
            log.debug("Webhook推送跳过：未配置 {} userId={}", KEY_WEBHOOK_URL, context.getUserId());
            return false;
        }
        try {
            RestTemplate restTemplate = new RestTemplate();
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            Map<String, Object> payload = new HashMap<String, Object>();
            payload.put("userId", context.getUserId());
            payload.put("dueCount", context.getDueCount());
            payload.put("deviceCount", devices == null ? 0 : devices.size());
            payload.put("channel", PushProviderType.WEBHOOK.getCode());
            restTemplate.postForEntity(url.trim(), new HttpEntity<Map<String, Object>>(payload, headers), String.class);
            return true;
        } catch (Exception e) {
            log.warn("Webhook推送失败 userId={} error={}", context.getUserId(), e.getMessage());
            context.markFailure("Webhook推送异常: " + e.getMessage());
            return false;
        }
    }
}
