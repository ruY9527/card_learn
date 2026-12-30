package com.card.learn.module.ai.service;

import com.card.learn.infrastructure.ai.LlmChatRequest;
import com.card.learn.infrastructure.ai.LlmChatResponse;
import com.card.learn.infrastructure.ai.LlmRuntimeConfig;
import com.card.learn.module.ai.model.dto.AiAdvancedPolicyDTO;
import com.card.learn.module.ai.model.dto.AiModelProfileDTO;
import com.card.learn.module.ai.model.vo.AiConfigTestVO;
import com.card.learn.module.ai.model.vo.AiModelAnalyticsVO;
import com.card.learn.module.ai.model.vo.AiModelProfileVO;
import lombok.Data;

import java.util.List;
import java.util.function.Consumer;
import java.util.function.Function;

/**
 * v7.0 多模型 AI 网关服务（档案池、场景路由、主备自动故障转移、高级策略与分析看板）
 */
public interface IAiModelGatewayService {

    String POLICY_CONFIG_KEY = "ai.v7_policy";

    List<AiModelProfileVO> listAllProfiles();

    List<AiModelProfileVO> listLearnerAvailableProfiles();

    AiModelProfileVO createProfile(AiModelProfileDTO dto);

    AiModelProfileVO updateProfile(Long profileId, AiModelProfileDTO dto);

    void deleteProfile(Long profileId);

    AiModelProfileVO setDefaultProfile(Long profileId);

    AiConfigTestVO testProfileConnection(Long profileId);

    AiAdvancedPolicyDTO getPolicy();

    AiAdvancedPolicyDTO savePolicy(AiAdvancedPolicyDTO dto);

    AiAdvancedPolicyDTO resetPolicy();

    /** 解析某次调用的候选模型运行时配置链（按优先级排列，自动去重） */
    List<ResolvedModelCandidate> resolveCandidates(String scene, Long requestedProfileId, boolean allowNonLearnerModels);

    /** 通过场景路由 + 主备自动故障转移执行一次对话调用 */
    RoutedChatResult executeWithFallback(
            String scene,
            Long requestedProfileId,
            boolean allowNonLearnerModels,
            Function<ResolvedModelCandidate, LlmChatRequest> requestBuilder);

    /** 通过场景路由 + 首包前主备故障转移执行一次 SSE 流式对话调用 */
    RoutedChatResult executeStreamWithFallback(
            String scene,
            Long requestedProfileId,
            boolean allowNonLearnerModels,
            Function<ResolvedModelCandidate, LlmChatRequest> requestBuilder,
            Consumer<String> onDelta);

    /** 查询指定天数内按模型与按场景维度的调用性能与预估成本 */
    AiModelAnalyticsVO getAnalytics(int days);

    @Data
    class ResolvedModelCandidate {
        private Long profileId;
        private String profileName;
        private LlmRuntimeConfig runtimeConfig;
        private Double sceneTemperature;
        private Integer sceneMaxTokens;
    }

    @Data
    class RoutedChatResult {
        private Long profileId;
        private String profileName;
        private String modelName;
        private boolean fallbackUsed;
        private String fallbackFrom;
        private long latencyMs;
        private LlmChatResponse response;
    }
}
