package com.card.learn.module.ai.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.card.learn.common.constant.AppMessages;
import com.card.learn.common.exception.BusinessException;
import com.card.learn.infrastructure.ai.LlmChatRequest;
import com.card.learn.infrastructure.ai.LlmChatResponse;
import com.card.learn.infrastructure.ai.LlmRuntimeConfig;
import com.card.learn.infrastructure.ai.OpenAiCompatibleClient;
import com.card.learn.infrastructure.security.SecurityUtils;
import com.card.learn.module.ai.mapper.BizAiModelProfileMapper;
import com.card.learn.module.ai.mapper.BizAiUsageLogMapper;
import com.card.learn.module.ai.model.dto.AiAdvancedPolicyDTO;
import com.card.learn.module.ai.model.dto.AiModelProfileDTO;
import com.card.learn.module.ai.model.entity.BizAiModelProfile;
import com.card.learn.module.ai.model.entity.BizAiUsageLog;
import com.card.learn.module.ai.model.vo.AiConfigTestVO;
import com.card.learn.module.ai.model.vo.AiModelAnalyticsVO;
import com.card.learn.module.ai.model.vo.AiModelProfileVO;
import com.card.learn.module.ai.service.AiConfigService;
import com.card.learn.module.ai.service.IAiModelGatewayService;
import com.card.learn.module.ai.support.AiModelAnalyticsSupport;
import com.card.learn.module.ai.support.AiModelProfileSupport;
import com.card.learn.module.ai.support.AiPolicySupport;
import com.card.learn.module.system.service.ISysConfigService;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;
import java.util.function.Function;

/**
 * v7.0 多模型 AI 网关服务实现（路由决策、故障转移与模型池调度）
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AiModelGatewayServiceImpl implements IAiModelGatewayService {

    private final BizAiModelProfileMapper profileMapper;
    private final BizAiUsageLogMapper usageLogMapper;
    private final ISysConfigService sysConfigService;
    private final AiConfigService legacyAiConfigService;
    private final OpenAiCompatibleClient llmClient;
    private final SecurityUtils securityUtils;
    private final ObjectMapper objectMapper;

    private volatile AiAdvancedPolicyDTO cachedPolicy;

    @Override
    public List<AiModelProfileVO> listAllProfiles() {
        List<BizAiModelProfile> list = profileMapper.selectList(
                new LambdaQueryWrapper<BizAiModelProfile>()
                        .orderByDesc(BizAiModelProfile::getIsDefault)
                        .orderByAsc(BizAiModelProfile::getPriority)
                        .orderByAsc(BizAiModelProfile::getProfileId));
        List<AiModelProfileVO> result = new ArrayList<AiModelProfileVO>();
        if (list != null) {
            for (BizAiModelProfile p : list) {
                result.add(AiModelProfileSupport.toVO(p, false));
            }
        }
        return result;
    }

    @Override
    public List<AiModelProfileVO> listLearnerAvailableProfiles() {
        if (!legacyAiConfigService.getRuntimeConfig().isEnabled()) {
            return new ArrayList<AiModelProfileVO>();
        }
        List<BizAiModelProfile> list = profileMapper.selectList(
                new LambdaQueryWrapper<BizAiModelProfile>()
                        .eq(BizAiModelProfile::getEnabled, 1)
                        .eq(BizAiModelProfile::getAllowLearnerSelect, 1)
                        .orderByDesc(BizAiModelProfile::getIsDefault)
                        .orderByAsc(BizAiModelProfile::getPriority));
        List<AiModelProfileVO> result = new ArrayList<AiModelProfileVO>();
        if (list != null) {
            for (BizAiModelProfile p : list) {
                if (!AiModelProfileSupport.isBlank(p.getBaseUrl()) && !AiModelProfileSupport.isBlank(p.getApiKey())) {
                    result.add(AiModelProfileSupport.toVO(p, true));
                }
            }
        }
        return result;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public AiModelProfileVO createProfile(AiModelProfileDTO dto) {
        AiModelProfileSupport.validateProfileDto(dto, true);
        BizAiModelProfile entity = new BizAiModelProfile();
        AiModelProfileSupport.applyDto(entity, dto, true);
        Long existingCount = profileMapper.selectCount(new LambdaQueryWrapper<BizAiModelProfile>());
        if (Boolean.TRUE.equals(dto.getIsDefault()) || existingCount == null || existingCount == 0L) {
            clearDefaultFlag();
            entity.setIsDefault(1);
        }
        entity.setCreateTime(LocalDateTime.now());
        entity.setUpdateTime(LocalDateTime.now());
        profileMapper.insert(entity);
        return AiModelProfileSupport.toVO(entity, false);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public AiModelProfileVO updateProfile(Long profileId, AiModelProfileDTO dto) {
        BizAiModelProfile entity = requireProfile(profileId);
        AiModelProfileSupport.validateProfileDto(dto, false);
        AiModelProfileSupport.applyDto(entity, dto, false);
        if (Boolean.TRUE.equals(dto.getIsDefault())) {
            clearDefaultFlag();
            entity.setIsDefault(1);
        }
        entity.setUpdateTime(LocalDateTime.now());
        profileMapper.updateById(entity);
        return AiModelProfileSupport.toVO(entity, false);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteProfile(Long profileId) {
        BizAiModelProfile entity = requireProfile(profileId);
        profileMapper.deleteById(profileId);
        if (Integer.valueOf(1).equals(entity.getIsDefault())) {
            List<BizAiModelProfile> rest = profileMapper.selectList(
                    new LambdaQueryWrapper<BizAiModelProfile>()
                            .orderByAsc(BizAiModelProfile::getPriority)
                            .last("LIMIT 1"));
            if (rest != null && !rest.isEmpty()) {
                BizAiModelProfile next = rest.get(0);
                next.setIsDefault(1);
                profileMapper.updateById(next);
            }
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public AiModelProfileVO setDefaultProfile(Long profileId) {
        BizAiModelProfile entity = requireProfile(profileId);
        clearDefaultFlag();
        entity.setIsDefault(1);
        entity.setEnabled(1);
        entity.setUpdateTime(LocalDateTime.now());
        profileMapper.updateById(entity);
        return AiModelProfileSupport.toVO(entity, false);
    }

    @Override
    public AiConfigTestVO testProfileConnection(Long profileId) {
        BizAiModelProfile profile = requireProfile(profileId);
        AiConfigTestVO vo = new AiConfigTestVO();
        if (AiModelProfileSupport.isBlank(profile.getBaseUrl()) || AiModelProfileSupport.isBlank(profile.getApiKey())) {
            vo.setSuccess(Boolean.FALSE);
            vo.setModel(profile.getModelName());
            vo.setMessage("该模型档案未配置 Base URL 或 API Key");
            return vo;
        }
        LlmRuntimeConfig cfg = AiModelProfileSupport.toRuntimeConfig(
                profile, 64, legacyAiConfigService.getRuntimeConfig().getDailyUserQuota());
        long start = System.currentTimeMillis();
        boolean ok = false;
        String err = null;
        try {
            LlmChatRequest req = LlmChatRequest.of(cfg.getModel(),
                    "你是连通性测试助手，请用一句简短的话回复。", "请回复：连接成功", 64);
            LlmChatResponse resp = llmClient.chat(cfg, req);
            vo.setSuccess(Boolean.TRUE);
            vo.setModel(resp.getModel());
            vo.setReply(resp.getContent());
            vo.setMessage("连接成功");
            ok = true;
        } catch (Exception e) {
            err = e.getMessage() == null ? AppMessages.AI_CALL_FAILED : e.getMessage();
            vo.setSuccess(Boolean.FALSE);
            vo.setModel(profile.getModelName());
            vo.setMessage(err);
        } finally {
            vo.setLatencyMs(System.currentTimeMillis() - start);
        }
        try {
            usageLogMapper.insert(AiModelProfileSupport.buildProfileTestLog(
                    profile, securityUtils.getCurrentUserId(), ok, err, vo.getLatencyMs()));
        } catch (Exception ex) {
            log.debug("记录模型连通性测试日志失败: {}", ex.getMessage());
        }
        return vo;
    }

    @Override
    public AiAdvancedPolicyDTO getPolicy() {
        AiAdvancedPolicyDTO local = cachedPolicy;
        if (local != null) {
            return local;
        }
        AiAdvancedPolicyDTO loaded = AiPolicySupport.loadPolicyFromDb(sysConfigService, objectMapper);
        cachedPolicy = loaded;
        return loaded;
    }

    @Override
    public AiAdvancedPolicyDTO savePolicy(AiAdvancedPolicyDTO dto) {
        AiAdvancedPolicyDTO normalized = AiPolicySupport.normalizePolicy(dto);
        AiPolicySupport.persistPolicy(sysConfigService, objectMapper, normalized);
        cachedPolicy = normalized;
        return normalized;
    }

    @Override
    public AiAdvancedPolicyDTO resetPolicy() {
        AiAdvancedPolicyDTO defaults = AiPolicySupport.buildDefaultPolicy();
        AiPolicySupport.persistPolicy(sysConfigService, objectMapper, defaults);
        cachedPolicy = defaults;
        return defaults;
    }

    public AiAdvancedPolicyDTO buildDefaultPolicy() {
        return AiPolicySupport.buildDefaultPolicy();
    }

    @Override
    public List<ResolvedModelCandidate> resolveCandidates(String scene, Long requestedProfileId, boolean allowNonLearnerModels) {
        LlmRuntimeConfig legacy = legacyAiConfigService.getRuntimeConfig();
        if (!legacy.isEnabled()) {
            throw new BusinessException(AppMessages.AI_DISABLED);
        }
        AiAdvancedPolicyDTO.SceneRouteItem route = AiPolicySupport.findSceneRoute(getPolicy(), scene);
        Double sceneTemp = route != null ? route.getTemperature() : null;
        Integer sceneMaxTokens = route != null ? route.getMaxTokens() : null;

        List<BizAiModelProfile> enabledProfiles = profileMapper.selectList(
                new LambdaQueryWrapper<BizAiModelProfile>()
                        .eq(BizAiModelProfile::getEnabled, 1)
                        .orderByDesc(BizAiModelProfile::getIsDefault)
                        .orderByAsc(BizAiModelProfile::getPriority));
        Map<Long, BizAiModelProfile> byId = new HashMap<Long, BizAiModelProfile>();
        BizAiModelProfile defaultProfile = null;
        if (enabledProfiles != null) {
            for (BizAiModelProfile p : enabledProfiles) {
                if (AiModelProfileSupport.isBlank(p.getBaseUrl()) || AiModelProfileSupport.isBlank(p.getApiKey())) {
                    continue;
                }
                byId.put(p.getProfileId(), p);
                if (Integer.valueOf(1).equals(p.getIsDefault()) && defaultProfile == null) {
                    defaultProfile = p;
                }
            }
        }

        List<ResolvedModelCandidate> chain = new ArrayList<ResolvedModelCandidate>();
        Set<Long> seen = new HashSet<Long>();

        if (requestedProfileId != null && byId.containsKey(requestedProfileId)) {
            BizAiModelProfile p = byId.get(requestedProfileId);
            if (allowNonLearnerModels || Integer.valueOf(1).equals(p.getAllowLearnerSelect())) {
                addCandidate(chain, seen, p, sceneTemp, sceneMaxTokens, legacy.getDailyUserQuota());
            }
        }
        if (route != null && route.getPrimaryProfileId() != null && byId.containsKey(route.getPrimaryProfileId())) {
            addCandidate(chain, seen, byId.get(route.getPrimaryProfileId()), sceneTemp, sceneMaxTokens, legacy.getDailyUserQuota());
        }
        if (route != null && route.getFallbackProfileId() != null && byId.containsKey(route.getFallbackProfileId())) {
            addCandidate(chain, seen, byId.get(route.getFallbackProfileId()), sceneTemp, sceneMaxTokens, legacy.getDailyUserQuota());
        }
        if (defaultProfile != null) {
            addCandidate(chain, seen, defaultProfile, sceneTemp, sceneMaxTokens, legacy.getDailyUserQuota());
        }
        if (enabledProfiles != null) {
            for (BizAiModelProfile p : enabledProfiles) {
                if (byId.containsKey(p.getProfileId())) {
                    addCandidate(chain, seen, p, sceneTemp, sceneMaxTokens, legacy.getDailyUserQuota());
                }
            }
        }
        if (chain.isEmpty() && legacy.isConfigured()) {
            ResolvedModelCandidate fallback = new ResolvedModelCandidate();
            fallback.setProfileId(null);
            fallback.setProfileName("默认配置 (" + legacy.getModel() + ")");
            fallback.setRuntimeConfig(legacy);
            fallback.setSceneTemperature(sceneTemp);
            fallback.setSceneMaxTokens(sceneMaxTokens != null ? sceneMaxTokens : legacy.getMaxTokens());
            chain.add(fallback);
        }
        if (chain.isEmpty()) {
            throw new BusinessException(AppMessages.AI_NOT_CONFIGURED);
        }
        return chain;
    }

    @Override
    public RoutedChatResult executeWithFallback(
            String scene, Long requestedProfileId, boolean allowNonLearnerModels,
            Function<ResolvedModelCandidate, LlmChatRequest> requestBuilder) {
        List<ResolvedModelCandidate> chain = resolveCandidates(scene, requestedProfileId, allowNonLearnerModels);
        RuntimeException lastError = null;
        String firstModel = chain.get(0).getRuntimeConfig().getModel();

        for (int i = 0; i < chain.size(); i++) {
            ResolvedModelCandidate candidate = chain.get(i);
            long start = System.currentTimeMillis();
            try {
                LlmChatRequest req = prepareRequest(requestBuilder.apply(candidate), candidate);
                LlmChatResponse resp = llmClient.chat(candidate.getRuntimeConfig(), req);
                return buildRoutedResult(candidate, resp, i > 0, firstModel, start);
            } catch (RuntimeException e) {
                lastError = e;
                log.warn("AI 路由调用失败 scene={} profile={} model={} (尝试 {}/{}): {}",
                        scene, candidate.getProfileName(), candidate.getRuntimeConfig().getModel(),
                        i + 1, chain.size(), e.getMessage());
            }
        }
        throw lastError != null ? lastError : new BusinessException(AppMessages.AI_CALL_FAILED);
    }

    @Override
    public RoutedChatResult executeStreamWithFallback(
            String scene, Long requestedProfileId, boolean allowNonLearnerModels,
            Function<ResolvedModelCandidate, LlmChatRequest> requestBuilder,
            final Consumer<String> onDelta) {
        List<ResolvedModelCandidate> chain = resolveCandidates(scene, requestedProfileId, allowNonLearnerModels);
        RuntimeException lastError = null;
        String firstModel = chain.get(0).getRuntimeConfig().getModel();

        for (int i = 0; i < chain.size(); i++) {
            ResolvedModelCandidate candidate = chain.get(i);
            long start = System.currentTimeMillis();
            final AtomicBoolean emitted = new AtomicBoolean(false);
            try {
                LlmChatRequest req = prepareRequest(requestBuilder.apply(candidate), candidate);
                Consumer<String> trackingConsumer = new Consumer<String>() {
                    @Override
                    public void accept(String chunk) {
                        if (chunk != null && !chunk.isEmpty()) {
                            emitted.set(true);
                            if (onDelta != null) {
                                onDelta.accept(chunk);
                            }
                        }
                    }
                };
                LlmChatResponse resp;
                if (Boolean.FALSE.equals(req.getStream())) {
                    resp = llmClient.chat(candidate.getRuntimeConfig(), req);
                    if (resp.getContent() != null && !resp.getContent().isEmpty()) {
                        trackingConsumer.accept(resp.getContent());
                    }
                } else {
                    resp = llmClient.streamChat(candidate.getRuntimeConfig(), req, trackingConsumer);
                }
                return buildRoutedResult(candidate, resp, i > 0, firstModel, start);
            } catch (RuntimeException e) {
                lastError = e;
                log.warn("AI 流式路由调用失败 scene={} profile={} model={} (尝试 {}/{}): {}",
                        scene, candidate.getProfileName(), candidate.getRuntimeConfig().getModel(),
                        i + 1, chain.size(), e.getMessage());
                if (emitted.get()) {
                    throw e;
                }
            }
        }
        throw lastError != null ? lastError : new BusinessException(AppMessages.AI_CALL_FAILED);
    }

    @Override
    public AiModelAnalyticsVO getAnalytics(int days) {
        int safeDays = Math.max(1, Math.min(90, days));
        LocalDateTime since = LocalDateTime.now().minusDays(safeDays);
        List<BizAiUsageLog> logs = usageLogMapper.selectList(
                new LambdaQueryWrapper<BizAiUsageLog>().ge(BizAiUsageLog::getCreateTime, since));
        List<BizAiModelProfile> profiles = profileMapper.selectList(new LambdaQueryWrapper<BizAiModelProfile>());
        return AiModelAnalyticsSupport.buildAnalytics(safeDays, logs, profiles);
    }

    private LlmChatRequest prepareRequest(LlmChatRequest req, ResolvedModelCandidate candidate) {
        if (req.getModel() == null || req.getModel().trim().isEmpty()) {
            req.setModel(candidate.getRuntimeConfig().getModel());
        }
        if (req.getTemperature() == null && candidate.getSceneTemperature() != null) {
            req.setTemperature(candidate.getSceneTemperature());
        }
        if (req.getMaxTokens() == null && candidate.getSceneMaxTokens() != null) {
            req.setMaxTokens(candidate.getSceneMaxTokens());
        }
        return req;
    }

    private RoutedChatResult buildRoutedResult(ResolvedModelCandidate candidate, LlmChatResponse resp,
                                               boolean fallbackUsed, String firstModel, long startMs) {
        RoutedChatResult result = new RoutedChatResult();
        result.setProfileId(candidate.getProfileId());
        result.setProfileName(candidate.getProfileName());
        result.setModelName(resp.getModel() != null ? resp.getModel() : candidate.getRuntimeConfig().getModel());
        result.setFallbackUsed(fallbackUsed);
        result.setFallbackFrom(fallbackUsed ? firstModel : null);
        result.setLatencyMs(System.currentTimeMillis() - startMs);
        result.setResponse(resp);
        return result;
    }

    private void addCandidate(List<ResolvedModelCandidate> chain, Set<Long> seen,
                              BizAiModelProfile p, Double sceneTemp, Integer sceneMaxTokens, int dailyQuota) {
        if (p == null || !seen.add(p.getProfileId())) {
            return;
        }
        ResolvedModelCandidate cand = new ResolvedModelCandidate();
        cand.setProfileId(p.getProfileId());
        cand.setProfileName(p.getProfileName());
        cand.setRuntimeConfig(AiModelProfileSupport.toRuntimeConfig(p, sceneMaxTokens, dailyQuota));
        cand.setSceneTemperature(sceneTemp != null ? sceneTemp : (p.getTemperature() == null ? 0.7 : p.getTemperature().doubleValue()));
        cand.setSceneMaxTokens(sceneMaxTokens != null ? sceneMaxTokens : (p.getMaxTokens() == null ? 2048 : p.getMaxTokens()));
        chain.add(cand);
    }

    private void clearDefaultFlag() {
        profileMapper.update(null, new LambdaUpdateWrapper<BizAiModelProfile>().set(BizAiModelProfile::getIsDefault, 0));
    }

    private BizAiModelProfile requireProfile(Long profileId) {
        BizAiModelProfile p = profileId == null ? null : profileMapper.selectById(profileId);
        if (p == null) {
            throw new BusinessException("AI 模型档案不存在");
        }
        return p;
    }
}
