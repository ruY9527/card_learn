package com.card.learn.module.ai.tutor.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.card.learn.common.exception.BusinessException;
import com.card.learn.infrastructure.ai.LlmChatRequest;
import com.card.learn.infrastructure.ai.LlmChatResponse;
import com.card.learn.infrastructure.ai.LlmRuntimeConfig;
import com.card.learn.infrastructure.ai.OpenAiCompatibleClient;
import com.card.learn.module.ai.model.dto.AiAdvancedPolicyDTO;
import com.card.learn.module.ai.service.AiConfigService;
import com.card.learn.module.ai.service.AiQuotaService;
import com.card.learn.module.ai.service.IAiModelGatewayService;
import com.card.learn.module.ai.support.AiCompanionCacheSupport;
import com.card.learn.module.ai.support.AiPromptTemplates;
import com.card.learn.module.ai.support.RagContextRetriever;
import com.card.learn.module.ai.tutor.mapper.BizAiTutorMessageMapper;
import com.card.learn.module.ai.tutor.mapper.BizAiTutorSessionMapper;
import com.card.learn.module.ai.tutor.model.dto.TutorMessageSendDTO;
import com.card.learn.module.ai.tutor.model.dto.TutorSessionCreateDTO;
import com.card.learn.module.ai.tutor.model.dto.TutorSessionSettingsDTO;
import com.card.learn.module.ai.tutor.model.entity.BizAiTutorMessage;
import com.card.learn.module.ai.tutor.model.entity.BizAiTutorSession;
import com.card.learn.module.ai.tutor.model.vo.TutorMessageVO;
import com.card.learn.module.ai.tutor.model.vo.TutorReplyVO;
import com.card.learn.module.ai.tutor.model.vo.TutorSessionVO;
import com.card.learn.module.ai.tutor.service.IAiTutorService;
import com.card.learn.module.ai.tutor.support.TutorContextBuilder;
import com.card.learn.module.ai.tutor.support.TutorFormatSupport;
import com.card.learn.module.content.model.entity.BizCard;
import com.card.learn.module.content.service.IBizCardService;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ThreadFactory;
import java.util.function.Consumer;
import java.util.function.Function;

/**
 * AI 多轮苏格拉底私教服务实现（v3.0 + v7.0 三级上下文记忆、多模型路由、无缝切模型与 SSE 流式输出）
 * <p>安全：严格校验会话归属 userId 防 IDOR；每次追问复用 AiQuotaService 每日配额；
 * 仅将最近可配轮次热上下文 + L2 滚动压缩摘要送入 LLM；AI 未配置/超限/超时优雅降级为明确提示，零 500 崩溃。</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AiTutorServiceImpl implements IAiTutorService {

    private static final String ROLE_USER = "user";
    private static final String ROLE_ASSISTANT = "assistant";
    private static final String TUTOR_SCENE = "TUTOR";
    private static final String SUMMARY_SCENE = "SUMMARY";
    private static final int CONTENT_MIN = 1;
    private static final int CONTENT_MAX = 2000;
    private static final int TITLE_MAX = 128;
    private static final long SSE_TIMEOUT_MS = 180000L;

    private final BizAiTutorSessionMapper sessionMapper;
    private final BizAiTutorMessageMapper messageMapper;
    private final IBizCardService cardService;
    private final AiConfigService aiConfigService;
    private final AiQuotaService aiQuotaService;
    private final OpenAiCompatibleClient llmClient;
    private final AiCompanionCacheSupport cacheSupport;
    private final RagContextRetriever ragContextRetriever;
    private final TutorContextBuilder contextBuilder;
    private final ObjectMapper objectMapper;

    /** v7.0 多模型路由网关（采用可选 setter 注入以 100% 保持既有 10 参构造器兼容单测） */
    private IAiModelGatewayService gatewayService;

    private final ExecutorService sseExecutor = Executors.newFixedThreadPool(8, new ThreadFactory() {
        @Override
        public Thread newThread(Runnable r) {
            Thread t = new Thread(r, "ai-tutor-sse");
            t.setDaemon(true);
            return t;
        }
    });

    @Autowired(required = false)
    public void setGatewayService(IAiModelGatewayService gatewayService) {
        this.gatewayService = gatewayService;
    }

    @Override
    public List<TutorSessionVO> listSessions(Long userId) {
        requireUser(userId);
        List<BizAiTutorSession> sessions = sessionMapper.selectList(
                new LambdaQueryWrapper<BizAiTutorSession>()
                        .eq(BizAiTutorSession::getUserId, userId)
                        .orderByDesc(BizAiTutorSession::getLastActiveAt));
        List<TutorSessionVO> result = new ArrayList<TutorSessionVO>();
        if (sessions != null) {
            for (BizAiTutorSession session : sessions) {
                result.add(TutorFormatSupport.toSessionVO(session));
            }
        }
        return result;
    }

    @Override
    public TutorSessionVO createSession(Long userId, TutorSessionCreateDTO dto) {
        requireUser(userId);
        TutorSessionCreateDTO req = dto == null ? new TutorSessionCreateDTO() : dto;
        BizAiTutorSession session = new BizAiTutorSession();
        session.setUserId(userId);
        session.setCardId(req.getCardId());
        session.setSubjectId(req.getSubjectId());
        session.setMode(TutorFormatSupport.normalizeMode(req.getMode()));
        session.setTitle(TutorFormatSupport.resolveTitle(req));
        if (req.getProfileId() != null && req.getProfileId() > 0L) {
            session.setProfileId(req.getProfileId());
        }
        if (session.getSubjectId() == null && req.getCardId() != null) {
            BizCard card = cardService.getById(req.getCardId());
            if (card != null) {
                session.setSubjectId(card.getSubjectId());
            }
        }
        LocalDateTime now = LocalDateTime.now();
        session.setMessageCount(0);
        session.setLastActiveAt(now);
        session.setCreateTime(now);
        sessionMapper.insert(session);
        return TutorFormatSupport.toSessionVO(session);
    }

    @Override
    public List<TutorMessageVO> listMessages(Long userId, Long sessionId) {
        BizAiTutorSession session = requireOwnedSession(userId, sessionId);
        List<BizAiTutorMessage> messages = loadHistory(session.getSessionId());
        List<TutorMessageVO> result = new ArrayList<TutorMessageVO>();
        for (BizAiTutorMessage message : messages) {
            result.add(TutorFormatSupport.toMessageVO(objectMapper, message));
        }
        return result;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public TutorReplyVO sendMessage(Long userId, Long sessionId, TutorMessageSendDTO dto) {
        return executeTurn(userId, sessionId, dto, false, null);
    }

    @Override
    public SseEmitter streamMessage(final Long userId, final Long sessionId, final TutorMessageSendDTO dto) {
        // 先同步完成归属与参数校验，避免非法请求挂起 SSE 连接
        requireOwnedSession(userId, sessionId);
        String content = dto == null ? "" : (dto.getContent() == null ? "" : dto.getContent().trim());
        if (content.length() < CONTENT_MIN || content.length() > CONTENT_MAX) {
            throw new BusinessException("追问内容需在 1-2000 字之间");
        }

        final SseEmitter emitter = new SseEmitter(SSE_TIMEOUT_MS);
        sseExecutor.submit(new Runnable() {
            @Override
            public void run() {
                try {
                    TutorReplyVO reply = executeTurn(userId, sessionId, dto, true, new Consumer<String>() {
                        @Override
                        public void accept(String delta) {
                            sendSseEvent(emitter, "delta", buildDeltaPayload(delta));
                        }
                    });
                    sendSseEvent(emitter, "done", reply);
                    emitter.complete();
                } catch (Exception e) {
                    Map<String, Object> err = new HashMap<String, Object>();
                    err.put("message", e.getMessage() == null ? "流式对话失败" : e.getMessage());
                    sendSseEvent(emitter, "error", err);
                    emitter.complete();
                }
            }
        });
        return emitter;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public TutorSessionVO updateSessionSettings(Long userId, Long sessionId, TutorSessionSettingsDTO dto) {
        BizAiTutorSession session = requireOwnedSession(userId, sessionId);
        if (dto != null) {
            if (dto.getProfileId() != null) {
                session.setProfileId(dto.getProfileId() > 0L ? dto.getProfileId() : null);
            }
            if (dto.getMode() != null && !dto.getMode().trim().isEmpty()) {
                session.setMode(TutorFormatSupport.normalizeMode(dto.getMode()));
            }
            if (dto.getTitle() != null && !dto.getTitle().trim().isEmpty()) {
                String trimmed = dto.getTitle().trim();
                session.setTitle(trimmed.length() > TITLE_MAX ? trimmed.substring(0, TITLE_MAX) : trimmed);
            }
            session.setLastActiveAt(LocalDateTime.now());
            sessionMapper.updateById(session);
        }
        return TutorFormatSupport.toSessionVO(session);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public TutorSessionVO summarizeSession(Long userId, Long sessionId) {
        BizAiTutorSession session = requireOwnedSession(userId, sessionId);
        List<BizAiTutorMessage> history = loadHistory(session.getSessionId());
        if (history.size() < 2) {
            throw new BusinessException("当前会话消息过少，暂无需压缩摘要");
        }
        List<BizAiTutorMessage> toCompress = new ArrayList<BizAiTutorMessage>();
        Long watermark = session.getSummaryUntilMsgId();
        for (BizAiTutorMessage msg : history) {
            if (watermark != null && msg.getMessageId() != null && msg.getMessageId() <= watermark) {
                continue;
            }
            toCompress.add(msg);
        }
        if (toCompress.isEmpty()) {
            return TutorFormatSupport.toSessionVO(session);
        }
        String newSummary = runSummaryCompression(userId, session, toCompress);
        if (newSummary == null || newSummary.trim().isEmpty()) {
            throw new BusinessException("生成上下文摘要失败，请确认 AI 模型已正确配置");
        }
        BizAiTutorMessage last = toCompress.get(toCompress.size() - 1);
        session.setSummaryText(newSummary.trim());
        if (last.getMessageId() != null) {
            session.setSummaryUntilMsgId(last.getMessageId());
        }
        session.setLastActiveAt(LocalDateTime.now());
        sessionMapper.updateById(session);
        return TutorFormatSupport.toSessionVO(session);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public TutorSessionVO clearSummary(Long userId, Long sessionId) {
        BizAiTutorSession session = requireOwnedSession(userId, sessionId);
        session.setSummaryText(null);
        session.setSummaryUntilMsgId(null);
        session.setLastActiveAt(LocalDateTime.now());
        sessionMapper.updateById(session);
        return TutorFormatSupport.toSessionVO(session);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteSession(Long userId, Long sessionId) {
        BizAiTutorSession session = requireOwnedSession(userId, sessionId);
        messageMapper.delete(new LambdaQueryWrapper<BizAiTutorMessage>()
                .eq(BizAiTutorMessage::getSessionId, session.getSessionId()));
        sessionMapper.deleteById(session.getSessionId());
    }

    private TutorReplyVO executeTurn(Long userId, Long sessionId, TutorMessageSendDTO dto,
                                     final boolean preferStream, final Consumer<String> onDelta) {
        final BizAiTutorSession session = requireOwnedSession(userId, sessionId);
        final String content = dto == null ? "" : (dto.getContent() == null ? "" : dto.getContent().trim());
        if (content.length() < CONTENT_MIN || content.length() > CONTENT_MAX) {
            throw new BusinessException("追问内容需在 1-2000 字之间");
        }
        final List<BizAiTutorMessage> history = loadHistory(session.getSessionId());
        BizAiTutorMessage userMessage = insertMessage(session.getSessionId(), ROLE_USER, content, null, null, 0);

        String replyContent = "";
        String modelName = null;
        Long hitProfileId = null;
        boolean fallbackUsed = false;
        String ragSourcesJson = null;
        int tokenUsed = 0;
        boolean degraded = false;
        String degradeReason = "";
        long start = System.currentTimeMillis();
        boolean quotaConsumed = false;
        LlmChatResponse response = null;

        AiAdvancedPolicyDTO.ContextPolicy ctxPolicy = resolveContextPolicy();
        final int windowTurns = ctxPolicy.getWindowTurns() > 0 ? ctxPolicy.getWindowTurns() : TutorContextBuilder.MAX_TURNS;
        final boolean useRag = dto == null || dto.getUseRag() == null || Boolean.TRUE.equals(dto.getUseRag());
        final boolean streamEnabled = preferStream && ctxPolicy.isStreamEnabled();
        final Long requestedProfileId = (dto != null && dto.getProfileId() != null && dto.getProfileId() > 0L)
                ? dto.getProfileId() : session.getProfileId();

        try {
            if (gatewayService == null) {
                // 兼容单测或未注入多模型网关时的经典单模型分支
                LlmRuntimeConfig config = aiConfigService.getRequiredRuntimeConfig();
                if (!aiQuotaService.tryConsume(userId)) {
                    degraded = true;
                    degradeReason = "今日 AI 配额已用完，请明天再试；追问内容已保存";
                } else {
                    quotaConsumed = true;
                    RagContextRetriever.RagBundle rag = useRag
                            ? ragContextRetriever.retrieve(userId, session.getCardId())
                            : new RagContextRetriever.RagBundle("", new ArrayList<com.card.learn.module.ai.model.vo.AiCompanionVO.RagSourceVO>());
                    String requestedStage = dto == null ? null : dto.getStageCode();
                    LlmChatRequest request = contextBuilder.buildRequest(
                            config, buildSystemPrompt(session, rag, requestedStage), history, content);
                    response = llmClient.chat(config, request);
                    replyContent = response.getContent() == null ? "" : response.getContent().trim();
                    if (replyContent.isEmpty()) {
                        degraded = true;
                        degradeReason = "AI 返回内容为空，请稍后重试";
                        aiQuotaService.refund(userId);
                        quotaConsumed = false;
                    } else {
                        if (onDelta != null) {
                            onDelta.accept(replyContent);
                        }
                        modelName = response.getModel() != null ? response.getModel() : config.getModel();
                        tokenUsed = Math.max(0, response.getTotalTokens());
                        ragSourcesJson = TutorFormatSupport.serializeSources(objectMapper, rag.getSources());
                    }
                }
            } else {
                // v7.0 多模型网关路由 + 自动降级 + 三级上下文装配
                if (!aiConfigService.getRuntimeConfig().isEnabled()) {
                    throw new BusinessException("AI 功能未开启，请联系管理员在系统设置中启用");
                }
                if (!aiQuotaService.tryConsume(userId)) {
                    degraded = true;
                    degradeReason = "今日 AI 配额已用完，请明天再试；追问内容已保存";
                } else {
                    quotaConsumed = true;
                    final RagContextRetriever.RagBundle rag = useRag
                            ? ragContextRetriever.retrieve(userId, session.getCardId())
                            : new RagContextRetriever.RagBundle("", new ArrayList<com.card.learn.module.ai.model.vo.AiCompanionVO.RagSourceVO>());
                    final String requestedStage = dto == null ? null : dto.getStageCode();
                    final String sysPrompt = buildSystemPrompt(session, rag, requestedStage);

                    Function<IAiModelGatewayService.ResolvedModelCandidate, LlmChatRequest> builder =
                            new Function<IAiModelGatewayService.ResolvedModelCandidate, LlmChatRequest>() {
                                @Override
                                public LlmChatRequest apply(IAiModelGatewayService.ResolvedModelCandidate cand) {
                                    LlmRuntimeConfig rc = cand.getRuntimeConfig();
                                    return contextBuilder.buildRequest(
                                            rc,
                                            sysPrompt,
                                            session.getSummaryText(),
                                            history,
                                            content,
                                            windowTurns,
                                            cand.getSceneTemperature(),
                                            streamEnabled);
                                }
                            };

                    IAiModelGatewayService.RoutedChatResult routed = streamEnabled
                            ? gatewayService.executeStreamWithFallback(TUTOR_SCENE, requestedProfileId, false, builder, onDelta)
                            : gatewayService.executeWithFallback(TUTOR_SCENE, requestedProfileId, false, builder);
                    response = routed.getResponse();
                    replyContent = response == null || response.getContent() == null ? "" : response.getContent().trim();
                    if (replyContent.isEmpty()) {
                        degraded = true;
                        degradeReason = "AI 返回内容为空，请稍后重试";
                        aiQuotaService.refund(userId);
                        quotaConsumed = false;
                    } else {
                        if (!streamEnabled && onDelta != null) {
                            onDelta.accept(replyContent);
                        }
                        hitProfileId = routed.getProfileId();
                        fallbackUsed = routed.isFallbackUsed();
                        modelName = routed.getModelName();
                        tokenUsed = Math.max(0, response.getTotalTokens());
                        ragSourcesJson = TutorFormatSupport.serializeSources(objectMapper, rag.getSources());
                    }
                }
            }
        } catch (BusinessException e) {
            degraded = true;
            degradeReason = e.getMessage();
            if (quotaConsumed) {
                aiQuotaService.refund(userId);
            }
        } catch (RuntimeException e) {
            degraded = true;
            degradeReason = "AI 服务暂时不可用，请稍后重试";
            if (quotaConsumed) {
                aiQuotaService.refund(userId);
            }
        }

        if (degraded) {
            replyContent = "【AI 私教暂不可用】" + degradeReason + "。你的追问已保留在本会话中。";
            if (onDelta != null) {
                onDelta.accept(replyContent);
            }
        }

        if (hitProfileId != null || fallbackUsed) {
            cacheSupport.recordUsage(userId, TUTOR_SCENE, session.getCardId(), hitProfileId, fallbackUsed,
                    modelName, response, System.currentTimeMillis() - start, false, !degraded, degraded ? degradeReason : null);
        } else {
            cacheSupport.recordUsage(userId, TUTOR_SCENE, session.getCardId(), modelName, response,
                    System.currentTimeMillis() - start, false, !degraded, degraded ? degradeReason : null);
        }

        BizAiTutorMessage assistant = insertMessage(session.getSessionId(), ROLE_ASSISTANT,
                replyContent, ragSourcesJson, modelName, tokenUsed);

        int messageCount = history.size() + 2;
        session.setMessageCount(messageCount);
        session.setLastActiveAt(LocalDateTime.now());

        // v7.0 自动 L2 滚动压缩摘要：仅在对话成功、网关可用、策略开启且达到触发轮次阈值时触发
        if (!degraded && gatewayService != null && ctxPolicy.isAutoSummaryEnabled()) {
            int triggerTurns = ctxPolicy.getSummaryTriggerTurns() > 0 ? ctxPolicy.getSummaryTriggerTurns() : 8;
            if (messageCount >= triggerTurns * 2) {
                List<BizAiTutorMessage> fullHistory = new ArrayList<BizAiTutorMessage>(history);
                fullHistory.add(userMessage);
                fullHistory.add(assistant);
                int keepRecentTurns = Math.max(4, Math.min(windowTurns, triggerTurns / 2 + 2));
                List<BizAiTutorMessage> overflow = contextBuilder.collectOverflowMessages(
                        fullHistory, session.getSummaryUntilMsgId(), keepRecentTurns);
                if (overflow.size() >= 4) {
                    try {
                        String compressed = runSummaryCompression(userId, session, overflow);
                        if (compressed != null && !compressed.trim().isEmpty()) {
                            session.setSummaryText(compressed.trim());
                            BizAiTutorMessage lastOverflow = overflow.get(overflow.size() - 1);
                            if (lastOverflow.getMessageId() != null) {
                                session.setSummaryUntilMsgId(lastOverflow.getMessageId());
                            }
                        }
                    } catch (Exception ex) {
                        log.warn("自动 L2 滚动摘要压缩跳过 sessionId={}: {}", session.getSessionId(), ex.getMessage());
                    }
                }
            }
        }
        sessionMapper.updateById(session);

        TutorReplyVO vo = new TutorReplyVO();
        vo.setSessionId(session.getSessionId());
        vo.setUserMessage(TutorFormatSupport.toMessageVO(objectMapper, userMessage));
        vo.setAssistantMessage(TutorFormatSupport.toMessageVO(objectMapper, assistant));
        vo.setDegraded(degraded);
        vo.setDegradeReason(degradeReason);
        vo.setMessageCount(messageCount);
        vo.setProfileId(hitProfileId);
        vo.setModelName(modelName);
        vo.setFallbackUsed(fallbackUsed);
        vo.setSummaryText(session.getSummaryText());
        vo.setRemainingToday(aiQuotaService.getQuotaInfo(userId).getRemainingToday());
        return vo;
    }

    private String runSummaryCompression(Long userId, final BizAiTutorSession session,
                                         final List<BizAiTutorMessage> messagesToCompress) {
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

    private AiAdvancedPolicyDTO.ContextPolicy resolveContextPolicy() {
        if (gatewayService != null) {
            try {
                AiAdvancedPolicyDTO policy = gatewayService.getPolicy();
                if (policy != null && policy.getContextPolicy() != null) {
                    return policy.getContextPolicy();
                }
            } catch (Exception ignored) {
                // 使用默认策略兜底
            }
        }
        return new AiAdvancedPolicyDTO().getContextPolicy();
    }

    private Map<String, Object> buildDeltaPayload(String delta) {
        Map<String, Object> payload = new HashMap<String, Object>();
        payload.put("text", delta == null ? "" : delta);
        return payload;
    }

    private void sendSseEvent(SseEmitter emitter, String eventName, Object data) {
        try {
            emitter.send(SseEmitter.event()
                    .name(eventName)
                    .data(objectMapper.writeValueAsString(data), MediaType.APPLICATION_JSON));
        } catch (Exception ignored) {
            // 客户端断开连接时静默忽略
        }
    }

    private Long requireUser(Long userId) {
        if (userId == null) {
            throw new BusinessException("请先登录");
        }
        return userId;
    }

    private BizAiTutorSession requireOwnedSession(Long userId, Long sessionId) {
        requireUser(userId);
        if (sessionId == null) {
            throw new BusinessException("私教会话不存在或无权访问");
        }
        BizAiTutorSession session = sessionMapper.selectById(sessionId);
        if (session == null || !userId.equals(session.getUserId())) {
            throw new BusinessException("私教会话不存在或无权访问");
        }
        return session;
    }

    private List<BizAiTutorMessage> loadHistory(Long sessionId) {
        List<BizAiTutorMessage> messages = messageMapper.selectList(
                new LambdaQueryWrapper<BizAiTutorMessage>()
                        .eq(BizAiTutorMessage::getSessionId, sessionId)
                        .orderByAsc(BizAiTutorMessage::getMessageId));
        return messages == null ? new ArrayList<BizAiTutorMessage>() : messages;
    }

    private BizAiTutorMessage insertMessage(Long sessionId, String role, String content,
                                            String ragSourcesJson, String modelName, int tokenUsed) {
        BizAiTutorMessage message = new BizAiTutorMessage();
        message.setSessionId(sessionId);
        message.setRole(role);
        message.setContent(content);
        message.setRagSourcesJson(ragSourcesJson);
        message.setModelName(modelName);
        message.setTokenUsed(tokenUsed);
        message.setCreateTime(LocalDateTime.now());
        messageMapper.insert(message);
        return message;
    }

    private String buildSystemPrompt(BizAiTutorSession session, RagContextRetriever.RagBundle rag, String stageCode) {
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
        String stageInstruction = TutorContextBuilder.buildStageInstruction(resolveStageCode(session, stageCode));
        return basePrompt + "\n\n" + stageInstruction;
    }

    /**
     * 解析当前会话学段编码（v6.4）：优先使用前端透传学段，未传入时安全回退 POSTGRAD。
     */
    private String resolveStageCode(BizAiTutorSession session, String stageCode) {
        if (stageCode != null && !stageCode.trim().isEmpty()) {
            return stageCode.trim().toUpperCase();
        }
        return "POSTGRAD";
    }
}
