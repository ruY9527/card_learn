package com.card.learn.module.ai.tutor.support;

import com.card.learn.infrastructure.ai.LlmChatRequest;
import com.card.learn.infrastructure.ai.LlmChatResponse;
import com.card.learn.infrastructure.ai.LlmRuntimeConfig;
import com.card.learn.infrastructure.ai.OpenAiCompatibleClient;
import com.card.learn.module.ai.model.dto.AiAdvancedPolicyDTO;
import com.card.learn.module.ai.service.AiConfigService;
import com.card.learn.module.ai.service.IAiModelGatewayService;
import com.card.learn.module.ai.support.AiCompanionCacheSupport;
import com.card.learn.module.ai.support.AiPromptTemplates;
import com.card.learn.module.ai.support.RagContextRetriever;
import com.card.learn.module.ai.tutor.model.entity.BizAiTutorMessage;
import com.card.learn.module.ai.tutor.model.entity.BizAiTutorSession;
import com.card.learn.module.content.model.entity.BizCard;
import com.card.learn.module.content.service.IBizCardService;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.MediaType;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

/**
 * AI 私教 L2 滚动摘要压缩、系统提示组装与 SSE 事件发送支撑
 */
@Slf4j
public final class TutorSummarySupport {

    private static final String SUMMARY_SCENE = "SUMMARY";

    private TutorSummarySupport() {
    }

    public static String runSummaryCompression(Long userId,
                                               final BizAiTutorSession session,
                                               final List<BizAiTutorMessage> messagesToCompress,
                                               TutorContextBuilder contextBuilder,
                                               IAiModelGatewayService gatewayService,
                                               AiConfigService aiConfigService,
                                               OpenAiCompatibleClient llmClient,
                                               AiCompanionCacheSupport cacheSupport) {
        if (messagesToCompress == null || messagesToCompress.isEmpty()) {
            return session.getSummaryText();
        }
        final List<LlmChatRequest.Message> summaryMsgs = contextBuilder.buildSummaryMessages(
                session.getSummaryText(), messagesToCompress);
        long start = System.currentTimeMillis();
        if (gatewayService != null) {
            IAiModelGatewayService.RoutedChatResult res = gatewayService.executeWithFallback(
                    SUMMARY_SCENE, null, true,
                    new Function<IAiModelGatewayService.ResolvedModelCandidate, LlmChatRequest>() {
                        @Override
                        public LlmChatRequest apply(IAiModelGatewayService.ResolvedModelCandidate cand) {
                            return LlmChatRequest.builder()
                                    .model(cand.getRuntimeConfig().getModel())
                                    .messages(summaryMsgs)
                                    .temperature(0.2)
                                    .maxTokens(512)
                                    .stream(Boolean.FALSE)
                                    .build();
                        }
                    });
            LlmChatResponse resp = res.getResponse();
            cacheSupport.recordUsage(userId, SUMMARY_SCENE, session.getCardId(), res.getProfileId(), res.isFallbackUsed(),
                    res.getModelName(), resp, System.currentTimeMillis() - start, false, true, null);
            return resp == null ? null : resp.getContent();
        }
        LlmRuntimeConfig cfg = aiConfigService.getRequiredRuntimeConfig();
        LlmChatRequest req = LlmChatRequest.builder()
                .model(cfg.getModel())
                .messages(summaryMsgs)
                .temperature(0.2)
                .maxTokens(512)
                .stream(Boolean.FALSE)
                .build();
        LlmChatResponse resp = llmClient.chat(cfg, req);
        cacheSupport.recordUsage(userId, SUMMARY_SCENE, session.getCardId(),
                resp.getModel() != null ? resp.getModel() : cfg.getModel(),
                resp, System.currentTimeMillis() - start, false, true, null);
        return resp.getContent();
    }

    public static AiAdvancedPolicyDTO.ContextPolicy resolveContextPolicy(IAiModelGatewayService gatewayService) {
        if (gatewayService != null) {
            try {
                AiAdvancedPolicyDTO policy = gatewayService.getPolicy();
                if (policy != null && policy.getContextPolicy() != null) {
                    return policy.getContextPolicy();
                }
            } catch (Exception ex) {
                log.debug("读取上下文策略失败，回退默认配置: {}", ex.getMessage());
            }
        }
        return new AiAdvancedPolicyDTO().getContextPolicy();
    }

    public static Map<String, Object> buildDeltaPayload(String delta) {
        Map<String, Object> payload = new HashMap<String, Object>();
        payload.put("text", delta == null ? "" : delta);
        return payload;
    }

    public static void sendSseEvent(SseEmitter emitter, ObjectMapper objectMapper, String eventName, Object data) {
        try {
            emitter.send(SseEmitter.event()
                    .name(eventName)
                    .data(objectMapper.writeValueAsString(data), MediaType.APPLICATION_JSON));
        } catch (Exception ex) {
            log.debug("SSE 推送跳过 event={}: {}", eventName, ex.getMessage());
        }
    }

    public static String buildSystemPrompt(IBizCardService cardService, BizAiTutorSession session,
                                           RagContextRetriever.RagBundle rag, String stageCode) {
        String front = null;
        String back = null;
        if (session.getCardId() != null) {
            BizCard card = cardService.getById(session.getCardId());
            if (card != null) {
                front = card.getFrontContent();
                back = card.getBackContent();
            }
        }
        String basePrompt = AiPromptTemplates.tutorSystemPrompt(session.getMode(), front, back,
                rag == null ? "" : rag.getContextText());
        String resolvedStage = (stageCode != null && !stageCode.trim().isEmpty())
                ? stageCode.trim().toUpperCase() : "POSTGRAD";
        String stageInstruction = TutorContextBuilder.buildStageInstruction(resolvedStage);
        return basePrompt + "\n\n" + stageInstruction;
    }
}
