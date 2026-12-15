package com.card.learn.module.ai.service.impl;

import com.card.learn.common.constant.AppMessages;
import com.card.learn.common.exception.BusinessException;
import com.card.learn.infrastructure.ai.LlmChatRequest;
import com.card.learn.infrastructure.ai.LlmChatResponse;
import com.card.learn.infrastructure.ai.LlmRuntimeConfig;
import com.card.learn.infrastructure.ai.OpenAiCompatibleClient;
import com.card.learn.infrastructure.security.SecurityUtils;
import com.card.learn.module.ai.mapper.BizAiUsageLogMapper;
import com.card.learn.module.ai.model.dto.AiConfigUpdateDTO;
import com.card.learn.module.ai.model.entity.BizAiUsageLog;
import com.card.learn.module.ai.model.vo.AiConfigTestVO;
import com.card.learn.module.ai.model.vo.AiConfigVO;
import com.card.learn.module.ai.service.AiConfigService;
import com.card.learn.module.system.model.entity.SysConfig;
import com.card.learn.module.system.service.ISysConfigService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;

/**
 * AI 动态配置服务实现
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AiConfigServiceImpl implements AiConfigService {

    public static final String KEY_ENABLED = "ai.enabled";
    public static final String KEY_BASE_URL = "ai.base_url";
    public static final String KEY_API_KEY = "ai.api_key";
    public static final String KEY_MODEL = "ai.model";
    public static final String KEY_TIMEOUT_SECONDS = "ai.timeout_seconds";
    public static final String KEY_MAX_TOKENS = "ai.max_tokens";
    public static final String KEY_DAILY_USER_QUOTA = "ai.daily_user_quota";

    private static final String DEFAULT_BASE_URL = "https://api.openai.com/v1";
    private static final String DEFAULT_MODEL = "gpt-4o-mini";
    private static final int DEFAULT_TIMEOUT_SECONDS = 60;
    private static final int DEFAULT_MAX_TOKENS = 2048;
    private static final int DEFAULT_DAILY_QUOTA = 20;
    private static final long CACHE_TTL_MILLIS = 30_000L;

    private static final int TIMEOUT_MIN = 5;
    private static final int TIMEOUT_MAX = 300;
    private static final int MAX_TOKENS_MIN = 128;
    private static final int MAX_TOKENS_MAX = 32768;
    private static final int QUOTA_MIN = 0;
    private static final int QUOTA_MAX = 1000;

    private final ISysConfigService sysConfigService;
    private final OpenAiCompatibleClient llmClient;
    private final BizAiUsageLogMapper usageLogMapper;
    private final SecurityUtils securityUtils;

    private volatile LlmRuntimeConfig cachedConfig;
    private volatile long cacheExpireAt = 0L;

    @Override
    public LlmRuntimeConfig getRuntimeConfig() {
        long now = System.currentTimeMillis();
        LlmRuntimeConfig cached = cachedConfig;
        if (cached != null && now < cacheExpireAt) {
            return cached;
        }
        synchronized (this) {
            now = System.currentTimeMillis();
            if (cachedConfig != null && now < cacheExpireAt) {
                return cachedConfig;
            }
            LlmRuntimeConfig fresh = loadRuntimeConfig();
            cachedConfig = fresh;
            cacheExpireAt = now + CACHE_TTL_MILLIS;
            return fresh;
        }
    }

    @Override
    public LlmRuntimeConfig getRequiredRuntimeConfig() {
        LlmRuntimeConfig config = getRuntimeConfig();
        if (!config.isEnabled()) {
            throw new BusinessException(AppMessages.AI_DISABLED);
        }
        if (isBlank(config.getBaseUrl()) || isBlank(config.getApiKey())) {
            throw new BusinessException(AppMessages.AI_NOT_CONFIGURED);
        }
        return config;
    }

    @Override
    public AiConfigVO getConfigVO() {
        return toConfigVO(getRuntimeConfig());
    }

    @Override
    public AiConfigVO updateConfig(AiConfigUpdateDTO dto) {
        if (dto == null) {
            throw new BusinessException(AppMessages.CONFIG_VALUE_REQUIRED);
        }
        if (dto.getEnabled() != null) {
            saveConfigValue(KEY_ENABLED, String.valueOf(dto.getEnabled()));
        }
        if (dto.getBaseUrl() != null) {
            String baseUrl = dto.getBaseUrl().trim();
            if (!baseUrl.isEmpty() && !baseUrl.startsWith("http://") && !baseUrl.startsWith("https://")) {
                throw new BusinessException("AI 接口地址需以 http:// 或 https:// 开头");
            }
            if (!baseUrl.isEmpty()) {
                saveConfigValue(KEY_BASE_URL, baseUrl);
            }
        }
        // API Key 留空（或仍为脱敏掩码）表示保留原值
        if (dto.getApiKey() != null && !dto.getApiKey().trim().isEmpty()
                && !dto.getApiKey().contains("****")) {
            saveConfigValue(KEY_API_KEY, dto.getApiKey().trim());
        }
        if (dto.getModel() != null && !dto.getModel().trim().isEmpty()) {
            saveConfigValue(KEY_MODEL, dto.getModel().trim());
        }
        if (dto.getTimeoutSeconds() != null) {
            int timeout = dto.getTimeoutSeconds();
            if (timeout < TIMEOUT_MIN || timeout > TIMEOUT_MAX) {
                throw new BusinessException("请求超时时间需在 5-300 秒之间");
            }
            saveConfigValue(KEY_TIMEOUT_SECONDS, String.valueOf(timeout));
        }
        if (dto.getMaxTokens() != null) {
            int maxTokens = dto.getMaxTokens();
            if (maxTokens < MAX_TOKENS_MIN || maxTokens > MAX_TOKENS_MAX) {
                throw new BusinessException("最大输出 Token 需在 128-32768 之间");
            }
            saveConfigValue(KEY_MAX_TOKENS, String.valueOf(maxTokens));
        }
        if (dto.getDailyUserQuota() != null) {
            int quota = dto.getDailyUserQuota();
            if (quota < QUOTA_MIN || quota > QUOTA_MAX) {
                throw new BusinessException("每日用户配额需在 0-1000 之间");
            }
            saveConfigValue(KEY_DAILY_USER_QUOTA, String.valueOf(quota));
        }
        invalidateCache();
        return getConfigVO();
    }

    @Override
    public AiConfigTestVO testConnection() {
        LlmRuntimeConfig current = getRuntimeConfig();
        AiConfigTestVO result = new AiConfigTestVO();
        if (isBlank(current.getBaseUrl()) || isBlank(current.getApiKey())) {
            result.setSuccess(Boolean.FALSE);
            result.setMessage(AppMessages.AI_NOT_CONFIGURED);
            return result;
        }
        int testMaxTokens = Math.max(16, Math.min(64, current.getMaxTokens()));
        LlmRuntimeConfig testConfig = LlmRuntimeConfig.builder()
                .enabled(true)
                .baseUrl(current.getBaseUrl())
                .apiKey(current.getApiKey())
                .model(current.getModel())
                .timeoutSeconds(current.getTimeoutSeconds())
                .maxTokens(testMaxTokens)
                .dailyUserQuota(current.getDailyUserQuota())
                .build();
        long start = System.currentTimeMillis();
        boolean success = false;
        String errorMsg = null;
        try {
            LlmChatRequest request = LlmChatRequest.of(testConfig.getModel(),
                    "你是连通性测试助手，请用一句简短的话回复。",
                    "请回复：连接成功", testMaxTokens);
            LlmChatResponse response = llmClient.chat(testConfig, request);
            result.setSuccess(Boolean.TRUE);
            result.setModel(response.getModel());
            result.setReply(response.getContent());
            result.setMessage("连接成功");
            success = true;
        } catch (Exception e) {
            errorMsg = e.getMessage() == null ? AppMessages.AI_CALL_FAILED : e.getMessage();
            result.setSuccess(Boolean.FALSE);
            result.setModel(testConfig.getModel());
            result.setMessage(errorMsg);
        } finally {
            result.setLatencyMs(System.currentTimeMillis() - start);
        }
        recordTestUsage(success, errorMsg, current.getModel(), result.getLatencyMs());
        return result;
    }

    @Override
    public void invalidateCache() {
        cachedConfig = null;
        cacheExpireAt = 0L;
    }

    /**
     * 从 sys_config 加载 ai.* 配置
     */
    private LlmRuntimeConfig loadRuntimeConfig() {
        LlmRuntimeConfig config = new LlmRuntimeConfig();
        config.setEnabled("true".equalsIgnoreCase(getValue(KEY_ENABLED, "false")));
        config.setBaseUrl(getValue(KEY_BASE_URL, DEFAULT_BASE_URL));
        config.setApiKey(getValue(KEY_API_KEY, ""));
        config.setModel(getValue(KEY_MODEL, DEFAULT_MODEL));
        config.setTimeoutSeconds(parseInt(getValue(KEY_TIMEOUT_SECONDS, null), DEFAULT_TIMEOUT_SECONDS, TIMEOUT_MIN, TIMEOUT_MAX));
        config.setMaxTokens(parseInt(getValue(KEY_MAX_TOKENS, null), DEFAULT_MAX_TOKENS, MAX_TOKENS_MIN, MAX_TOKENS_MAX));
        config.setDailyUserQuota(parseInt(getValue(KEY_DAILY_USER_QUOTA, null), DEFAULT_DAILY_QUOTA, QUOTA_MIN, QUOTA_MAX));
        return config;
    }

    private AiConfigVO toConfigVO(LlmRuntimeConfig config) {
        AiConfigVO vo = new AiConfigVO();
        vo.setEnabled(config.isEnabled());
        vo.setBaseUrl(config.getBaseUrl());
        vo.setApiKey(config.getMaskedApiKey());
        vo.setApiKeyConfigured(!isBlank(config.getApiKey()));
        vo.setModel(config.getModel());
        vo.setTimeoutSeconds(config.getTimeoutSeconds());
        vo.setMaxTokens(config.getMaxTokens());
        vo.setDailyUserQuota(config.getDailyUserQuota());
        return vo;
    }

    private void saveConfigValue(String key, String value) {
        boolean updated = sysConfigService.updateConfigValue(key, value);
        if (updated) {
            return;
        }
        SysConfig config = new SysConfig();
        config.setConfigKey(key);
        config.setConfigValue(value);
        config.setConfigType("string");
        config.setDescription("v1.5 AI 动态配置");
        sysConfigService.save(config);
        log.info("新增 AI 配置项: {}", key);
    }

    private void recordTestUsage(boolean success, String errorMsg, String modelName, long latencyMs) {
        try {
            BizAiUsageLog usage = new BizAiUsageLog();
            Long userId = securityUtils.getCurrentUserId();
            usage.setUserId(userId == null ? 0L : userId);
            usage.setScene("TEST");
            usage.setModelName(modelName);
            usage.setPromptTokens(0);
            usage.setCompletionTokens(0);
            usage.setTotalTokens(0);
            usage.setLatencyMs((int) Math.min(Integer.MAX_VALUE, latencyMs));
            usage.setCacheHit(0);
            usage.setSuccess(success ? 1 : 0);
            if (errorMsg != null) {
                usage.setErrorMsg(errorMsg.length() > 250 ? errorMsg.substring(0, 250) : errorMsg);
            }
            usage.setCreateTime(LocalDateTime.now());
            usageLogMapper.insert(usage);
        } catch (Exception e) {
            log.warn("记录 AI 连通性测试日志失败: {}", e.getClass().getSimpleName());
        }
    }

    private String getValue(String key, String defaultValue) {
        String value = sysConfigService.getConfigValue(key);
        if (value == null || value.trim().isEmpty()) {
            return defaultValue;
        }
        return value.trim();
    }

    private int parseInt(String raw, int defaultValue, int min, int max) {
        if (raw == null || raw.trim().isEmpty()) {
            return defaultValue;
        }
        try {
            int value = Integer.parseInt(raw.trim());
            if (value < min || value > max) {
                return defaultValue;
            }
            return value;
        } catch (NumberFormatException e) {
            return defaultValue;
        }
    }

    private boolean isBlank(String value) {
        return value == null || value.trim().isEmpty();
    }
}
