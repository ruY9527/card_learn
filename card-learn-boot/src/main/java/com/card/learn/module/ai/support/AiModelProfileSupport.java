package com.card.learn.module.ai.support;

import com.card.learn.common.exception.BusinessException;
import com.card.learn.infrastructure.ai.LlmRuntimeConfig;
import com.card.learn.module.ai.converter.AiModelProfileConverter;
import com.card.learn.module.ai.model.dto.AiModelProfileDTO;
import com.card.learn.module.ai.model.entity.BizAiModelProfile;
import com.card.learn.module.ai.model.entity.BizAiUsageLog;
import com.card.learn.module.ai.model.vo.AiModelProfileVO;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * AI 模型档案参数校验、实体赋值与运行时配置转换支撑
 */
public final class AiModelProfileSupport {

    private AiModelProfileSupport() {
    }

    public static void validateProfileDto(AiModelProfileDTO dto, boolean creating) {
        if (dto == null) {
            throw new BusinessException("模型档案参数不能为空");
        }
        if (creating && isBlank(dto.getProfileName())) {
            throw new BusinessException("请填写模型档案名称");
        }
        if (creating && isBlank(dto.getBaseUrl())) {
            throw new BusinessException("请填写 Base URL");
        }
        if (!isBlank(dto.getBaseUrl())) {
            String u = dto.getBaseUrl().trim();
            if (!u.startsWith("http://") && !u.startsWith("https://")) {
                throw new BusinessException("Base URL 需以 http:// 或 https:// 开头");
            }
        }
        if (creating && isBlank(dto.getModelName())) {
            throw new BusinessException("请填写模型名称");
        }
    }

    public static void applyDto(BizAiModelProfile e, AiModelProfileDTO dto, boolean creating) {
        if (!isBlank(dto.getProfileName())) e.setProfileName(dto.getProfileName().trim());
        if (!isBlank(dto.getProviderCode())) e.setProviderCode(dto.getProviderCode().trim().toUpperCase());
        else if (creating) e.setProviderCode("OPENAI");
        if (!isBlank(dto.getProtocol())) e.setProtocol(dto.getProtocol().trim().toUpperCase());
        else if (creating) e.setProtocol("OPENAI_COMPATIBLE");
        if (!isBlank(dto.getBaseUrl())) e.setBaseUrl(dto.getBaseUrl().trim());
        if (dto.getApiKey() != null && !dto.getApiKey().trim().isEmpty() && !dto.getApiKey().contains("****")) {
            e.setApiKey(dto.getApiKey().trim());
        } else if (creating && e.getApiKey() == null) {
            e.setApiKey("");
        }
        if (!isBlank(dto.getModelName())) e.setModelName(dto.getModelName().trim());
        e.setTemperature(dto.getTemperature() != null ? dto.getTemperature() : (creating ? new BigDecimal("0.70") : e.getTemperature()));
        e.setMaxTokens(dto.getMaxTokens() != null ? Math.max(128, Math.min(32768, dto.getMaxTokens())) : (creating ? 2048 : e.getMaxTokens()));
        e.setTimeoutSeconds(dto.getTimeoutSeconds() != null ? Math.max(5, Math.min(300, dto.getTimeoutSeconds())) : (creating ? 60 : e.getTimeoutSeconds()));
        e.setContextWindow(dto.getContextWindow() != null ? Math.max(4096, Math.min(2000000, dto.getContextWindow())) : (creating ? 32768 : e.getContextWindow()));
        if (dto.getSupportsStream() != null) e.setSupportsStream(dto.getSupportsStream() ? 1 : 0);
        else if (creating) e.setSupportsStream(1);
        if (dto.getAllowLearnerSelect() != null) e.setAllowLearnerSelect(dto.getAllowLearnerSelect() ? 1 : 0);
        else if (creating) e.setAllowLearnerSelect(1);
        if (dto.getPriority() != null) e.setPriority(dto.getPriority());
        else if (creating) e.setPriority(10);
        if (dto.getEnabled() != null) e.setEnabled(dto.getEnabled() ? 1 : 0);
        else if (creating) e.setEnabled(1);
        if (dto.getInputPricePer1m() != null) e.setInputPricePer1m(dto.getInputPricePer1m());
        if (dto.getOutputPricePer1m() != null) e.setOutputPricePer1m(dto.getOutputPricePer1m());
        if (dto.getRemark() != null) e.setRemark(dto.getRemark().trim());
    }

    public static LlmRuntimeConfig toRuntimeConfig(BizAiModelProfile p, Integer overrideMaxTokens, int dailyUserQuota) {
        int maxTok = overrideMaxTokens != null ? overrideMaxTokens : (p.getMaxTokens() == null ? 2048 : p.getMaxTokens());
        int timeout = p.getTimeoutSeconds() == null ? 60 : p.getTimeoutSeconds();
        return LlmRuntimeConfig.builder()
                .enabled(true)
                .baseUrl(p.getBaseUrl())
                .apiKey(p.getApiKey())
                .model(p.getModelName())
                .timeoutSeconds(timeout)
                .maxTokens(maxTok)
                .dailyUserQuota(dailyUserQuota)
                .build();
    }

    public static AiModelProfileVO toVO(BizAiModelProfile p, boolean learnerSafe) {
        return learnerSafe
                ? AiModelProfileConverter.INSTANCE.toLearnerVO(p)
                : AiModelProfileConverter.INSTANCE.toAdminVO(p);
    }

    public static BizAiUsageLog buildProfileTestLog(BizAiModelProfile profile, Long userId,
                                                    boolean ok, String err, long latencyMs) {
        BizAiUsageLog u = new BizAiUsageLog();
        u.setUserId(userId == null ? 0L : userId);
        u.setScene("TEST");
        u.setProfileId(profile.getProfileId());
        u.setModelName(profile.getModelName());
        u.setPromptTokens(0);
        u.setCompletionTokens(0);
        u.setTotalTokens(0);
        u.setLatencyMs((int) Math.min(Integer.MAX_VALUE, latencyMs));
        u.setCacheHit(0);
        u.setFallbackUsed(0);
        u.setSuccess(ok ? 1 : 0);
        if (err != null) {
            u.setErrorMsg(err.length() > 250 ? err.substring(0, 250) : err);
        }
        u.setCreateTime(LocalDateTime.now());
        return u;
    }

    public static boolean isBlank(String s) {
        return s == null || s.trim().isEmpty();
    }
}
