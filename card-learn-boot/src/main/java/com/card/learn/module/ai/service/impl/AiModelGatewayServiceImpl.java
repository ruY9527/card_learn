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
import com.card.learn.module.ai.converter.AiModelProfileConverter;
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
import com.card.learn.module.system.model.entity.SysConfig;
import com.card.learn.module.system.service.ISysConfigService;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;
import java.util.function.Function;

/**
 * v7.0 多模型 AI 网关服务实现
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
                result.add(toVO(p, false));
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
                if (p.getBaseUrl() != null && !p.getBaseUrl().trim().isEmpty()
                        && p.getApiKey() != null && !p.getApiKey().trim().isEmpty()) {
                    result.add(toVO(p, true));
                }
            }
        }
        return result;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public AiModelProfileVO createProfile(AiModelProfileDTO dto) {
        validateProfileDto(dto, true);
        BizAiModelProfile entity = new BizAiModelProfile();
        applyDto(entity, dto, true);
        Long existingCount = profileMapper.selectCount(new LambdaQueryWrapper<BizAiModelProfile>());
        if (Boolean.TRUE.equals(dto.getIsDefault()) || existingCount == null || existingCount == 0L) {
            clearDefaultFlag();
            entity.setIsDefault(1);
        }
        entity.setCreateTime(LocalDateTime.now());
        entity.setUpdateTime(LocalDateTime.now());
        profileMapper.insert(entity);
        return toVO(entity, false);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public AiModelProfileVO updateProfile(Long profileId, AiModelProfileDTO dto) {
        BizAiModelProfile entity = requireProfile(profileId);
        validateProfileDto(dto, false);
        applyDto(entity, dto, false);
        if (Boolean.TRUE.equals(dto.getIsDefault())) {
            clearDefaultFlag();
            entity.setIsDefault(1);
        }
        entity.setUpdateTime(LocalDateTime.now());
        profileMapper.updateById(entity);
        return toVO(entity, false);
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
        return toVO(entity, false);
    }

    @Override
    public AiConfigTestVO testProfileConnection(Long profileId) {
        BizAiModelProfile profile = requireProfile(profileId);
        AiConfigTestVO vo = new AiConfigTestVO();
        if (isBlank(profile.getBaseUrl()) || isBlank(profile.getApiKey())) {
            vo.setSuccess(Boolean.FALSE);
            vo.setModel(profile.getModelName());
            vo.setMessage("该模型档案未配置 Base URL 或 API Key");
            return vo;
        }
        LlmRuntimeConfig cfg = toRuntimeConfig(profile, 64);
        long start = System.currentTimeMillis();
        boolean ok = false;
        String err = null;
        try {
            LlmChatRequest req = LlmChatRequest.of(cfg.getModel(),
                    "你是连通性测试助手，请用一句简短的话回复。",
                    "请回复：连接成功", 64);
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
        recordProfileTestLog(profile, ok, err, vo.getLatencyMs());
        return vo;
    }

    @Override
    public AiAdvancedPolicyDTO getPolicy() {
        AiAdvancedPolicyDTO local = cachedPolicy;
        if (local != null) {
            return local;
        }
        AiAdvancedPolicyDTO loaded = loadPolicyFromDb();
        cachedPolicy = loaded;
        return loaded;
    }

    @Override
    public AiAdvancedPolicyDTO savePolicy(AiAdvancedPolicyDTO dto) {
        AiAdvancedPolicyDTO normalized = normalizePolicy(dto);
        persistPolicy(normalized);
        cachedPolicy = normalized;
        return normalized;
    }

    @Override
    public AiAdvancedPolicyDTO resetPolicy() {
        AiAdvancedPolicyDTO defaults = buildDefaultPolicy();
        persistPolicy(defaults);
        cachedPolicy = defaults;
        return defaults;
    }

    @Override
    public List<ResolvedModelCandidate> resolveCandidates(String scene, Long requestedProfileId, boolean allowNonLearnerModels) {
        LlmRuntimeConfig legacy = legacyAiConfigService.getRuntimeConfig();
        if (!legacy.isEnabled()) {
            throw new BusinessException(AppMessages.AI_DISABLED);
        }
        AiAdvancedPolicyDTO policy = getPolicy();
        AiAdvancedPolicyDTO.SceneRouteItem route = findSceneRoute(policy, scene);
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
                if (isBlank(p.getBaseUrl()) || isBlank(p.getApiKey())) {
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

        // 1. 用户/调用方显式指定
        if (requestedProfileId != null && byId.containsKey(requestedProfileId)) {
            BizAiModelProfile p = byId.get(requestedProfileId);
            if (allowNonLearnerModels || Integer.valueOf(1).equals(p.getAllowLearnerSelect())) {
                addCandidate(chain, seen, p, sceneTemp, sceneMaxTokens);
            }
        }
        // 2. 场景主模型
        if (route != null && route.getPrimaryProfileId() != null && byId.containsKey(route.getPrimaryProfileId())) {
            addCandidate(chain, seen, byId.get(route.getPrimaryProfileId()), sceneTemp, sceneMaxTokens);
        }
        // 3. 场景备用降级模型
        if (route != null && route.getFallbackProfileId() != null && byId.containsKey(route.getFallbackProfileId())) {
            addCandidate(chain, seen, byId.get(route.getFallbackProfileId()), sceneTemp, sceneMaxTokens);
        }
        // 4. 全局默认模型
        if (defaultProfile != null) {
            addCandidate(chain, seen, defaultProfile, sceneTemp, sceneMaxTokens);
        }
        // 5. 其他启用的高优先级模型作为兜底
        if (enabledProfiles != null) {
            for (BizAiModelProfile p : enabledProfiles) {
                if (byId.containsKey(p.getProfileId())) {
                    addCandidate(chain, seen, p, sceneTemp, sceneMaxTokens);
                }
            }
        }
        // 6. 向下兼容：若尚未创建任何模型档案，回退至旧版 ai.* 配置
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
            String scene,
            Long requestedProfileId,
            boolean allowNonLearnerModels,
            Function<ResolvedModelCandidate, LlmChatRequest> requestBuilder) {
        List<ResolvedModelCandidate> chain = resolveCandidates(scene, requestedProfileId, allowNonLearnerModels);
        RuntimeException lastError = null;
        String firstModel = chain.get(0).getRuntimeConfig().getModel();

        for (int i = 0; i < chain.size(); i++) {
            ResolvedModelCandidate candidate = chain.get(i);
            long start = System.currentTimeMillis();
            try {
                LlmChatRequest req = requestBuilder.apply(candidate);
                if (req.getModel() == null || req.getModel().trim().isEmpty()) {
                    req.setModel(candidate.getRuntimeConfig().getModel());
                }
                if (req.getTemperature() == null && candidate.getSceneTemperature() != null) {
                    req.setTemperature(candidate.getSceneTemperature());
                }
                if (req.getMaxTokens() == null && candidate.getSceneMaxTokens() != null) {
                    req.setMaxTokens(candidate.getSceneMaxTokens());
                }
                LlmChatResponse resp = llmClient.chat(candidate.getRuntimeConfig(), req);
                RoutedChatResult result = new RoutedChatResult();
                result.setProfileId(candidate.getProfileId());
                result.setProfileName(candidate.getProfileName());
                result.setModelName(resp.getModel() != null ? resp.getModel() : candidate.getRuntimeConfig().getModel());
                result.setFallbackUsed(i > 0);
                result.setFallbackFrom(i > 0 ? firstModel : null);
                result.setLatencyMs(System.currentTimeMillis() - start);
                result.setResponse(resp);
                return result;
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
            String scene,
            Long requestedProfileId,
            boolean allowNonLearnerModels,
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
                LlmChatRequest req = requestBuilder.apply(candidate);
                if (req.getModel() == null || req.getModel().trim().isEmpty()) {
                    req.setModel(candidate.getRuntimeConfig().getModel());
                }
                if (req.getTemperature() == null && candidate.getSceneTemperature() != null) {
                    req.setTemperature(candidate.getSceneTemperature());
                }
                if (req.getMaxTokens() == null && candidate.getSceneMaxTokens() != null) {
                    req.setMaxTokens(candidate.getSceneMaxTokens());
                }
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
                RoutedChatResult result = new RoutedChatResult();
                result.setProfileId(candidate.getProfileId());
                result.setProfileName(candidate.getProfileName());
                result.setModelName(resp.getModel() != null ? resp.getModel() : candidate.getRuntimeConfig().getModel());
                result.setFallbackUsed(i > 0);
                result.setFallbackFrom(i > 0 ? firstModel : null);
                result.setLatencyMs(System.currentTimeMillis() - start);
                result.setResponse(resp);
                return result;
            } catch (RuntimeException e) {
                lastError = e;
                log.warn("AI 流式路由调用失败 scene={} profile={} model={} (尝试 {}/{}): {}",
                        scene, candidate.getProfileName(), candidate.getRuntimeConfig().getModel(),
                        i + 1, chain.size(), e.getMessage());
                if (emitted.get()) {
                    // 已经向客户端吐出过首包，不再静默重放避免拼接错乱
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
        Map<String, BizAiModelProfile> priceByModel = new HashMap<String, BizAiModelProfile>();
        Map<Long, BizAiModelProfile> profileById = new HashMap<Long, BizAiModelProfile>();
        if (profiles != null) {
            for (BizAiModelProfile p : profiles) {
                profileById.put(p.getProfileId(), p);
                if (p.getModelName() != null) {
                    priceByModel.put(p.getModelName(), p);
                }
            }
        }

        AiModelAnalyticsVO vo = new AiModelAnalyticsVO();
        vo.setDays(safeDays);
        Map<String, AiModelAnalyticsVO.ModelMetricItem> modelMap = new LinkedHashMap<String, AiModelAnalyticsVO.ModelMetricItem>();
        Map<String, long[]> modelLatencyAcc = new HashMap<String, long[]>();
        Map<String, AiModelAnalyticsVO.SceneMetricItem> sceneMap = new LinkedHashMap<String, AiModelAnalyticsVO.SceneMetricItem>();
        Map<String, long[]> sceneAcc = new HashMap<String, long[]>();

        long totalReq = 0;
        long totalSuccess = 0;
        long totalTok = 0;
        long fallbackCnt = 0;
        double totalCost = 0.0;

        if (logs != null) {
            for (BizAiUsageLog item : logs) {
                totalReq++;
                boolean ok = Integer.valueOf(1).equals(item.getSuccess());
                if (ok) {
                    totalSuccess++;
                }
                if (Integer.valueOf(1).equals(item.getFallbackUsed())) {
                    fallbackCnt++;
                }
                int pt = item.getPromptTokens() == null ? 0 : Math.max(0, item.getPromptTokens());
                int ct = item.getCompletionTokens() == null ? 0 : Math.max(0, item.getCompletionTokens());
                int tt = item.getTotalTokens() == null ? (pt + ct) : Math.max(0, item.getTotalTokens());
                int lat = item.getLatencyMs() == null ? 0 : Math.max(0, item.getLatencyMs());
                totalTok += tt;

                String mName = isBlank(item.getModelName()) ? "unknown" : item.getModelName().trim();
                BizAiModelProfile prof = item.getProfileId() != null ? profileById.get(item.getProfileId()) : priceByModel.get(mName);
                double cost = estimateCost(prof, pt, ct);
                totalCost += cost;

                AiModelAnalyticsVO.ModelMetricItem mItem = modelMap.get(mName);
                if (mItem == null) {
                    mItem = new AiModelAnalyticsVO.ModelMetricItem();
                    mItem.setProfileId(item.getProfileId());
                    mItem.setModelName(mName);
                    modelMap.put(mName, mItem);
                    modelLatencyAcc.put(mName, new long[]{0L, 0L});
                }
                mItem.setRequests(mItem.getRequests() + 1);
                if (ok) {
                    mItem.setSuccessCount(mItem.getSuccessCount() + 1);
                }
                mItem.setPromptTokens(mItem.getPromptTokens() + pt);
                mItem.setCompletionTokens(mItem.getCompletionTokens() + ct);
                mItem.setTotalTokens(mItem.getTotalTokens() + tt);
                mItem.setEstimatedCost(round4(mItem.getEstimatedCost() + cost));
                modelLatencyAcc.get(mName)[0] += lat;
                modelLatencyAcc.get(mName)[1] += 1;

                String sc = isBlank(item.getScene()) ? "OTHER" : item.getScene().trim().toUpperCase();
                AiModelAnalyticsVO.SceneMetricItem sItem = sceneMap.get(sc);
                if (sItem == null) {
                    sItem = new AiModelAnalyticsVO.SceneMetricItem();
                    sItem.setScene(sc);
                    sceneMap.put(sc, sItem);
                    sceneAcc.put(sc, new long[]{0L, 0L, 0L});
                }
                sItem.setRequests(sItem.getRequests() + 1);
                sItem.setTotalTokens(sItem.getTotalTokens() + tt);
                sceneAcc.get(sc)[0] += ok ? 1 : 0;
                sceneAcc.get(sc)[1] += lat;
                sceneAcc.get(sc)[2] += 1;
            }
        }

        List<AiModelAnalyticsVO.ModelMetricItem> modelList = new ArrayList<AiModelAnalyticsVO.ModelMetricItem>();
        for (Map.Entry<String, AiModelAnalyticsVO.ModelMetricItem> e : modelMap.entrySet()) {
            AiModelAnalyticsVO.ModelMetricItem m = e.getValue();
            long[] acc = modelLatencyAcc.get(e.getKey());
            m.setAvgLatencyMs(acc[1] > 0 ? acc[0] / acc[1] : 0);
            m.setSuccessRate(m.getRequests() > 0 ? Math.round(m.getSuccessCount() * 1000.0 / m.getRequests()) / 10.0 : 0.0);
            modelList.add(m);
        }
        Collections.sort(modelList, new Comparator<AiModelAnalyticsVO.ModelMetricItem>() {
            @Override
            public int compare(AiModelAnalyticsVO.ModelMetricItem a, AiModelAnalyticsVO.ModelMetricItem b) {
                return Long.compare(b.getRequests(), a.getRequests());
            }
        });

        List<AiModelAnalyticsVO.SceneMetricItem> sceneList = new ArrayList<AiModelAnalyticsVO.SceneMetricItem>();
        for (Map.Entry<String, AiModelAnalyticsVO.SceneMetricItem> e : sceneMap.entrySet()) {
            AiModelAnalyticsVO.SceneMetricItem s = e.getValue();
            long[] acc = sceneAcc.get(e.getKey());
            s.setSuccessRate(acc[2] > 0 ? Math.round(acc[0] * 1000.0 / acc[2]) / 10.0 : 0.0);
            s.setAvgLatencyMs(acc[2] > 0 ? acc[1] / acc[2] : 0);
            sceneList.add(s);
        }

        vo.setTotalRequests(totalReq);
        vo.setTotalTokens(totalTok);
        vo.setFallbackCount(fallbackCnt);
        vo.setOverallSuccessRate(totalReq > 0 ? Math.round(totalSuccess * 1000.0 / totalReq) / 10.0 : 100.0);
        vo.setEstimatedCost(round4(totalCost));
        vo.setByModel(modelList);
        vo.setByScene(sceneList);
        return vo;
    }

    private void addCandidate(List<ResolvedModelCandidate> chain, Set<Long> seen,
                              BizAiModelProfile p, Double sceneTemp, Integer sceneMaxTokens) {
        if (p == null || !seen.add(p.getProfileId())) {
            return;
        }
        ResolvedModelCandidate cand = new ResolvedModelCandidate();
        cand.setProfileId(p.getProfileId());
        cand.setProfileName(p.getProfileName());
        cand.setRuntimeConfig(toRuntimeConfig(p, sceneMaxTokens));
        cand.setSceneTemperature(sceneTemp != null ? sceneTemp : (p.getTemperature() == null ? 0.7 : p.getTemperature().doubleValue()));
        cand.setSceneMaxTokens(sceneMaxTokens != null ? sceneMaxTokens : (p.getMaxTokens() == null ? 2048 : p.getMaxTokens()));
        chain.add(cand);
    }

    private LlmRuntimeConfig toRuntimeConfig(BizAiModelProfile p, Integer overrideMaxTokens) {
        int maxTok = overrideMaxTokens != null ? overrideMaxTokens : (p.getMaxTokens() == null ? 2048 : p.getMaxTokens());
        int timeout = p.getTimeoutSeconds() == null ? 60 : p.getTimeoutSeconds();
        return LlmRuntimeConfig.builder()
                .enabled(true)
                .baseUrl(p.getBaseUrl())
                .apiKey(p.getApiKey())
                .model(p.getModelName())
                .timeoutSeconds(timeout)
                .maxTokens(maxTok)
                .dailyUserQuota(legacyAiConfigService.getRuntimeConfig().getDailyUserQuota())
                .build();
    }

    private AiAdvancedPolicyDTO loadPolicyFromDb() {
        try {
            String raw = sysConfigService.getConfigValue(POLICY_CONFIG_KEY);
            if (raw != null && !raw.trim().isEmpty()) {
                return normalizePolicy(objectMapper.readValue(raw, AiAdvancedPolicyDTO.class));
            }
        } catch (Exception e) {
            log.warn("加载 ai.v7_policy 失败，回退默认策略: {}", e.getMessage());
        }
        return buildDefaultPolicy();
    }

    private void persistPolicy(AiAdvancedPolicyDTO dto) {
        try {
            String json = objectMapper.writeValueAsString(dto);
            SysConfig existing = sysConfigService.getConfigByKey(POLICY_CONFIG_KEY);
            if (existing == null) {
                SysConfig entity = new SysConfig();
                entity.setConfigKey(POLICY_CONFIG_KEY);
                entity.setConfigName("v7.0 AI 多模型路由与上下文策略");
                entity.setConfigType("json");
                entity.setDescription("场景路由、主备降级、三层上下文记忆及多AI圆桌剧本配置");
                entity.setConfigValue(json);
                sysConfigService.save(entity);
            } else {
                sysConfigService.updateConfigValue(POLICY_CONFIG_KEY, json);
            }
        } catch (Exception e) {
            throw new IllegalStateException("保存 AI 高级策略失败: " + e.getMessage(), e);
        }
    }

    public AiAdvancedPolicyDTO buildDefaultPolicy() {
        AiAdvancedPolicyDTO dto = new AiAdvancedPolicyDTO();

        List<AiAdvancedPolicyDTO.SceneRouteItem> routes = new ArrayList<AiAdvancedPolicyDTO.SceneRouteItem>();
        routes.add(routeItem("TUTOR", "多轮苏格拉底私教", 0.7, 2048));
        routes.add(routeItem("EXPLAIN", "卡片深入讲解", 0.6, 2048));
        routes.add(routeItem("COMPARE", "易混概念对比", 0.5, 2048));
        routes.add(routeItem("FEYNMAN", "费曼自测批改", 0.3, 1536));
        routes.add(routeItem("EXAM_GRADE", "真题简答批改", 0.2, 2048));
        routes.add(routeItem("CARD_CONVERT", "文本/URL 智能制卡", 0.3, 4096));
        routes.add(routeItem("MULTI_AGENT", "多 AI 自主协同讨论", 0.8, 1536));
        dto.setSceneRoutes(routes);

        AiAdvancedPolicyDTO.ContextPolicy ctx = new AiAdvancedPolicyDTO.ContextPolicy();
        ctx.setWindowTurns(10);
        ctx.setAutoSummaryEnabled(true);
        ctx.setSummaryTriggerTurns(8);
        ctx.setRagTopK(3);
        ctx.setInjectLearnerProfile(true);
        ctx.setStreamEnabled(true);
        dto.setContextPolicy(ctx);

        AiAdvancedPolicyDTO.DiscussionPolicy disc = new AiAdvancedPolicyDTO.DiscussionPolicy();
        disc.setEnabled(true);
        disc.setMaxRoundsLimit(6);
        disc.setDefaultRounds(3);
        disc.setMaxSessionTokens(24000);
        disc.setQuotaCostPerTurn(1);
        disc.setScripts(buildDefaultScripts());
        dto.setDiscussionPolicy(disc);

        return dto;
    }

    private List<AiAdvancedPolicyDTO.DiscussionScriptItem> buildDefaultScripts() {
        List<AiAdvancedPolicyDTO.DiscussionScriptItem> scripts = new ArrayList<AiAdvancedPolicyDTO.DiscussionScriptItem>();

        AiAdvancedPolicyDTO.DiscussionScriptItem trio = new AiAdvancedPolicyDTO.DiscussionScriptItem();
        trio.setCode("EXAM_TRIO");
        trio.setName("命题官 × 私教 × 挑刺专家（三方拆解）");
        trio.setDescription("主讲拆解原理 → 命题官追问变式与陷阱 → 挑刺专家提炼易混对比与记忆口诀");
        List<AiAdvancedPolicyDTO.DiscussionRoleTemplate> trioRoles = new ArrayList<AiAdvancedPolicyDTO.DiscussionRoleTemplate>();
        trioRoles.add(roleTpl("主讲私教", "LECTURER", "你是条理清晰的主讲导师，负责先搭建核心原理框架、给出直观推导或数值案例，并回应其他专家的追问。"));
        trioRoles.add(roleTpl("严厉命题官", "EXAMINER", "你是资深的考研/统考命题专家，善于针对前文讲解提出刁钻的边界条件、反例与常见命题陷阱。"));
        trioRoles.add(roleTpl("记忆总结官", "REVIEWER", "你是擅长归纳提炼的学霸助教，负责指出前两轮中最易混淆的要点，给出对比表或一句话记忆口诀。"));
        trio.setRoles(trioRoles);
        scripts.add(trio);

        AiAdvancedPolicyDTO.DiscussionScriptItem debate = new AiAdvancedPolicyDTO.DiscussionScriptItem();
        debate.setCode("DEBATE");
        debate.setName("正反方思辨辩论室");
        debate.setDescription("正方与反方围绕易混观点/主观辨析题展开交锋，最后凝练标准得分口径");
        List<AiAdvancedPolicyDTO.DiscussionRoleTemplate> debateRoles = new ArrayList<AiAdvancedPolicyDTO.DiscussionRoleTemplate>();
        debateRoles.add(roleTpl("正方辩手", "PRO", "你代表正方立场，紧扣教材定义与正向适用场景进行有理有据的论证，并回应反方质疑。"));
        debateRoles.add(roleTpl("反方质疑者", "CON", "你代表批判与反例视角，专门挑出正方论述中的前提假设漏洞、例外情况与易混误区。"));
        debate.setRoles(debateRoles);
        scripts.add(debate);

        AiAdvancedPolicyDTO.DiscussionScriptItem feynman = new AiAdvancedPolicyDTO.DiscussionScriptItem();
        feynman.setCode("FEYNMAN_DUO");
        feynman.setName("费曼互测演练（AI 学生 × AI 导师）");
        feynman.setDescription("模拟初学者不断追问“为什么”，导师层层剥笋讲透底层逻辑");
        List<AiAdvancedPolicyDTO.DiscussionRoleTemplate> feynmanRoles = new ArrayList<AiAdvancedPolicyDTO.DiscussionRoleTemplate>();
        feynmanRoles.add(roleTpl("好奇初学者", "STUDENT", "你是一名基础薄弱但爱钻牛角尖的备考学生，请用自己的大白话复述理解并故意暴露常见误区，向导师追问“为什么”。"));
        feynmanRoles.add(roleTpl("苏格拉底导师", "MENTOR", "你是耐心且犀利的苏格拉底式导师，精准纠正学生的概念偏差，用生活类比把底层逻辑讲透。"));
        feynman.setRoles(feynmanRoles);
        scripts.add(feynman);

        return scripts;
    }

    private AiAdvancedPolicyDTO normalizePolicy(AiAdvancedPolicyDTO in) {
        AiAdvancedPolicyDTO def = buildDefaultPolicy();
        if (in == null) {
            return def;
        }
        AiAdvancedPolicyDTO out = new AiAdvancedPolicyDTO();

        // Routes
        Map<String, AiAdvancedPolicyDTO.SceneRouteItem> inputRouteMap = new HashMap<String, AiAdvancedPolicyDTO.SceneRouteItem>();
        if (in.getSceneRoutes() != null) {
            for (AiAdvancedPolicyDTO.SceneRouteItem r : in.getSceneRoutes()) {
                if (r != null && !isBlank(r.getScene())) {
                    inputRouteMap.put(r.getScene().trim().toUpperCase(), r);
                }
            }
        }
        List<AiAdvancedPolicyDTO.SceneRouteItem> mergedRoutes = new ArrayList<AiAdvancedPolicyDTO.SceneRouteItem>();
        for (AiAdvancedPolicyDTO.SceneRouteItem base : def.getSceneRoutes()) {
            AiAdvancedPolicyDTO.SceneRouteItem custom = inputRouteMap.get(base.getScene());
            if (custom != null) {
                base.setPrimaryProfileId(custom.getPrimaryProfileId());
                base.setFallbackProfileId(custom.getFallbackProfileId());
                if (custom.getTemperature() != null) {
                    base.setTemperature(Math.max(0.0, Math.min(2.0, custom.getTemperature())));
                }
                if (custom.getMaxTokens() != null) {
                    base.setMaxTokens(Math.max(128, Math.min(32768, custom.getMaxTokens())));
                }
            }
            mergedRoutes.add(base);
        }
        out.setSceneRoutes(mergedRoutes);

        // Context
        AiAdvancedPolicyDTO.ContextPolicy cIn = in.getContextPolicy() == null ? def.getContextPolicy() : in.getContextPolicy();
        AiAdvancedPolicyDTO.ContextPolicy cOut = new AiAdvancedPolicyDTO.ContextPolicy();
        cOut.setWindowTurns(clamp(cIn.getWindowTurns(), 4, 20, 10));
        cOut.setAutoSummaryEnabled(cIn.isAutoSummaryEnabled());
        cOut.setSummaryTriggerTurns(clamp(cIn.getSummaryTriggerTurns(), 4, 20, 8));
        cOut.setRagTopK(Math.max(0, Math.min(8, cIn.getRagTopK())));
        cOut.setInjectLearnerProfile(cIn.isInjectLearnerProfile());
        cOut.setStreamEnabled(cIn.isStreamEnabled());
        out.setContextPolicy(cOut);

        // Discussion
        AiAdvancedPolicyDTO.DiscussionPolicy dIn = in.getDiscussionPolicy() == null ? def.getDiscussionPolicy() : in.getDiscussionPolicy();
        AiAdvancedPolicyDTO.DiscussionPolicy dOut = new AiAdvancedPolicyDTO.DiscussionPolicy();
        dOut.setEnabled(dIn.isEnabled());
        dOut.setMaxRoundsLimit(clamp(dIn.getMaxRoundsLimit(), 2, 8, 6));
        dOut.setDefaultRounds(clamp(dIn.getDefaultRounds(), 2, dOut.getMaxRoundsLimit(), 3));
        dOut.setMaxSessionTokens(clamp(dIn.getMaxSessionTokens(), 2000, 120000, 24000));
        dOut.setQuotaCostPerTurn(clamp(dIn.getQuotaCostPerTurn(), 0, 5, 1));
        dOut.setScripts(dIn.getScripts() != null && !dIn.getScripts().isEmpty() ? dIn.getScripts() : def.getDiscussionPolicy().getScripts());
        out.setDiscussionPolicy(dOut);

        return out;
    }

    private AiAdvancedPolicyDTO.SceneRouteItem findSceneRoute(AiAdvancedPolicyDTO policy, String scene) {
        if (policy == null || policy.getSceneRoutes() == null || isBlank(scene)) {
            return null;
        }
        String key = scene.trim().toUpperCase();
        for (AiAdvancedPolicyDTO.SceneRouteItem r : policy.getSceneRoutes()) {
            if (key.equalsIgnoreCase(r.getScene())) {
                return r;
            }
        }
        return null;
    }

    private void validateProfileDto(AiModelProfileDTO dto, boolean creating) {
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

    private void applyDto(BizAiModelProfile e, AiModelProfileDTO dto, boolean creating) {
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

    private AiModelProfileVO toVO(BizAiModelProfile p, boolean learnerSafe) {
        return learnerSafe
                ? AiModelProfileConverter.INSTANCE.toLearnerVO(p)
                : AiModelProfileConverter.INSTANCE.toAdminVO(p);
    }

    private void recordProfileTestLog(BizAiModelProfile profile, boolean ok, String err, long latencyMs) {
        try {
            BizAiUsageLog u = new BizAiUsageLog();
            Long uid = securityUtils.getCurrentUserId();
            u.setUserId(uid == null ? 0L : uid);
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
            usageLogMapper.insert(u);
        } catch (Exception ignored) {
        }
    }

    private double estimateCost(BizAiModelProfile profile, int promptTokens, int completionTokens) {
        if (profile == null) {
            return 0.0;
        }
        double inPrice = profile.getInputPricePer1m() == null ? 0.0 : profile.getInputPricePer1m().doubleValue();
        double outPrice = profile.getOutputPricePer1m() == null ? 0.0 : profile.getOutputPricePer1m().doubleValue();
        return (promptTokens * inPrice + completionTokens * outPrice) / 1_000_000.0;
    }

    private static double round4(double v) {
        return Math.round(v * 10000.0) / 10000.0;
    }

    private static int clamp(int val, int min, int max, int fallback) {
        if (val == 0 && min > 0) return fallback;
        return Math.max(min, Math.min(max, val));
    }

    private static boolean isBlank(String s) {
        return s == null || s.trim().isEmpty();
    }

    private static AiAdvancedPolicyDTO.SceneRouteItem routeItem(String scene, String label, double temp, int maxTok) {
        AiAdvancedPolicyDTO.SceneRouteItem item = new AiAdvancedPolicyDTO.SceneRouteItem();
        item.setScene(scene);
        item.setSceneLabel(label);
        item.setTemperature(temp);
        item.setMaxTokens(maxTok);
        return item;
    }

    private static AiAdvancedPolicyDTO.DiscussionRoleTemplate roleTpl(String name, String roleKey, String prompt) {
        AiAdvancedPolicyDTO.DiscussionRoleTemplate r = new AiAdvancedPolicyDTO.DiscussionRoleTemplate();
        r.setName(name);
        r.setRoleKey(roleKey);
        r.setPersonaPrompt(prompt);
        return r;
    }
}
