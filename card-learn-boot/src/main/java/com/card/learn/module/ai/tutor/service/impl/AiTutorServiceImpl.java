package com.card.learn.module.ai.tutor.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.card.learn.common.exception.BusinessException;
import com.card.learn.infrastructure.ai.LlmChatRequest;
import com.card.learn.infrastructure.ai.LlmChatResponse;
import com.card.learn.infrastructure.ai.LlmRuntimeConfig;
import com.card.learn.infrastructure.ai.OpenAiCompatibleClient;
import com.card.learn.module.ai.model.vo.AiCompanionVO;
import com.card.learn.module.ai.service.AiConfigService;
import com.card.learn.module.ai.service.AiQuotaService;
import com.card.learn.module.ai.support.AiCompanionCacheSupport;
import com.card.learn.module.ai.support.AiPromptTemplates;
import com.card.learn.module.ai.support.RagContextRetriever;
import com.card.learn.module.ai.tutor.mapper.BizAiTutorMessageMapper;
import com.card.learn.module.ai.tutor.mapper.BizAiTutorSessionMapper;
import com.card.learn.module.ai.tutor.model.dto.TutorMessageSendDTO;
import com.card.learn.module.ai.tutor.model.dto.TutorSessionCreateDTO;
import com.card.learn.module.ai.tutor.model.entity.BizAiTutorMessage;
import com.card.learn.module.ai.tutor.model.entity.BizAiTutorSession;
import com.card.learn.module.ai.tutor.model.vo.TutorMessageVO;
import com.card.learn.module.ai.tutor.model.vo.TutorReplyVO;
import com.card.learn.module.ai.tutor.model.vo.TutorSessionVO;
import com.card.learn.module.ai.tutor.service.IAiTutorService;
import com.card.learn.module.ai.tutor.support.TutorContextBuilder;
import com.card.learn.module.content.model.entity.BizCard;
import com.card.learn.module.content.service.IBizCardService;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * AI 多轮苏格拉底私教服务实现（v3.0）
 * <p>安全：严格校验会话归属 userId 防 IDOR；每次追问复用 AiQuotaService 每日配额；
 * 仅将最近 10 轮上下文送入 LLM；AI 未配置/超限/超时优雅降级为明确提示，零 500 崩溃。</p>
 */
@Service
@RequiredArgsConstructor
public class AiTutorServiceImpl implements IAiTutorService {

    private static final String MODE_SOCRATIC = "SOCRATIC";
    private static final String MODE_QA = "QA";
    private static final String MODE_EXAMPLE = "EXAMPLE";
    private static final String ROLE_USER = "user";
    private static final String ROLE_ASSISTANT = "assistant";
    private static final String TUTOR_SCENE = "TUTOR";
    private static final int CONTENT_MIN = 1;
    private static final int CONTENT_MAX = 2000;
    private static final int TITLE_MAX = 128;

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
                result.add(toSessionVO(session));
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
        session.setMode(normalizeMode(req.getMode()));
        session.setTitle(resolveTitle(req));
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
        return toSessionVO(session);
    }

    @Override
    public List<TutorMessageVO> listMessages(Long userId, Long sessionId) {
        BizAiTutorSession session = requireOwnedSession(userId, sessionId);
        List<BizAiTutorMessage> messages = loadHistory(session.getSessionId());
        List<TutorMessageVO> result = new ArrayList<TutorMessageVO>();
        for (BizAiTutorMessage message : messages) {
            result.add(toMessageVO(message));
        }
        return result;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public TutorReplyVO sendMessage(Long userId, Long sessionId, TutorMessageSendDTO dto) {
        BizAiTutorSession session = requireOwnedSession(userId, sessionId);
        String content = dto == null ? "" : (dto.getContent() == null ? "" : dto.getContent().trim());
        if (content.length() < CONTENT_MIN || content.length() > CONTENT_MAX) {
            throw new BusinessException("追问内容需在 1-2000 字之间");
        }
        List<BizAiTutorMessage> history = loadHistory(session.getSessionId());
        BizAiTutorMessage userMessage = insertMessage(session.getSessionId(), ROLE_USER, content, null, null, 0);

        String replyContent = "";
        String modelName = null;
        String ragSourcesJson = null;
        int tokenUsed = 0;
        boolean degraded = false;
        String degradeReason = "";
        long start = System.currentTimeMillis();
        boolean quotaConsumed = false;
        LlmChatResponse response = null;
        try {
            LlmRuntimeConfig config = aiConfigService.getRequiredRuntimeConfig();
            if (!aiQuotaService.tryConsume(userId)) {
                degraded = true;
                degradeReason = "今日 AI 配额已用完，请明天再试；追问内容已保存";
            } else {
                quotaConsumed = true;
                RagContextRetriever.RagBundle rag = ragContextRetriever.retrieve(userId, session.getCardId());
                String systemPrompt = buildSystemPrompt(session, rag);
                LlmChatRequest request = contextBuilder.buildRequest(config, systemPrompt, history, content);
                response = llmClient.chat(config, request);
                replyContent = response.getContent() == null ? "" : response.getContent().trim();
                if (replyContent.isEmpty()) {
                    degraded = true;
                    degradeReason = "AI 返回内容为空，请稍后重试";
                    if (quotaConsumed) {
                        aiQuotaService.refund(userId);
                        quotaConsumed = false;
                    }
                } else {
                    modelName = response.getModel() != null ? response.getModel() : config.getModel();
                    tokenUsed = Math.max(0, response.getTotalTokens());
                    ragSourcesJson = serializeSources(rag.getSources());
                }
            }
        } catch (BusinessException e) {
            degraded = true;
            degradeReason = e.getMessage();
            if (quotaConsumed) {
                aiQuotaService.refund(userId);
                quotaConsumed = false;
            }
        } catch (RuntimeException e) {
            degraded = true;
            degradeReason = "AI 服务暂时不可用，请稍后重试";
            if (quotaConsumed) {
                aiQuotaService.refund(userId);
                quotaConsumed = false;
            }
        }
        if (degraded) {
            replyContent = "【AI 私教暂不可用】" + degradeReason + "。你的追问已保留在本会话中。";
        }
        cacheSupport.recordUsage(userId, TUTOR_SCENE, session.getCardId(), modelName, response,
                System.currentTimeMillis() - start, false, !degraded, degraded ? degradeReason : null);
        BizAiTutorMessage assistant = insertMessage(session.getSessionId(), ROLE_ASSISTANT,
                replyContent, ragSourcesJson, modelName, tokenUsed);

        int messageCount = history.size() + 2;
        session.setMessageCount(messageCount);
        session.setLastActiveAt(LocalDateTime.now());
        sessionMapper.updateById(session);

        TutorReplyVO vo = new TutorReplyVO();
        vo.setSessionId(session.getSessionId());
        vo.setUserMessage(toMessageVO(userMessage));
        vo.setAssistantMessage(toMessageVO(assistant));
        vo.setDegraded(degraded);
        vo.setDegradeReason(degradeReason);
        vo.setMessageCount(messageCount);
        vo.setRemainingToday(aiQuotaService.getQuotaInfo(userId).getRemainingToday());
        return vo;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteSession(Long userId, Long sessionId) {
        BizAiTutorSession session = requireOwnedSession(userId, sessionId);
        messageMapper.delete(new LambdaQueryWrapper<BizAiTutorMessage>()
                .eq(BizAiTutorMessage::getSessionId, session.getSessionId()));
        sessionMapper.deleteById(session.getSessionId());
    }

    // ==================== 私有辅助 ====================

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

    private String buildSystemPrompt(BizAiTutorSession session, RagContextRetriever.RagBundle rag) {
        String front = null;
        String back = null;
        if (session.getCardId() != null) {
            BizCard card = cardService.getById(session.getCardId());
            if (card != null) {
                front = card.getFrontContent();
                back = card.getBackContent();
            }
        }
        return AiPromptTemplates.tutorSystemPrompt(session.getMode(), front, back,
                rag == null ? "" : rag.getContextText());
    }

    private String normalizeMode(String mode) {
        if (MODE_QA.equalsIgnoreCase(mode)) {
            return MODE_QA;
        }
        if (MODE_EXAMPLE.equalsIgnoreCase(mode)) {
            return MODE_EXAMPLE;
        }
        return MODE_SOCRATIC;
    }

    private String resolveTitle(TutorSessionCreateDTO dto) {
        if (dto.getTitle() != null && !dto.getTitle().trim().isEmpty()) {
            String trimmed = dto.getTitle().trim();
            return trimmed.length() > TITLE_MAX ? trimmed.substring(0, TITLE_MAX) : trimmed;
        }
        if (dto.getCardId() != null) {
            return "卡片 #" + dto.getCardId() + " 苏格拉底私教";
        }
        return "苏格拉底私教对话";
    }

    private String serializeSources(List<AiCompanionVO.RagSourceVO> sources) {
        if (sources == null || sources.isEmpty()) {
            return null;
        }
        try {
            return objectMapper.writeValueAsString(sources);
        } catch (Exception ignored) {
            return null;
        }
    }

    private List<AiCompanionVO.RagSourceVO> parseSources(String json) {
        if (json == null || json.trim().isEmpty()) {
            return new ArrayList<AiCompanionVO.RagSourceVO>();
        }
        try {
            List<AiCompanionVO.RagSourceVO> parsed = objectMapper.readValue(json,
                    new TypeReference<List<AiCompanionVO.RagSourceVO>>() {});
            return parsed == null ? new ArrayList<AiCompanionVO.RagSourceVO>() : parsed;
        } catch (Exception ignored) {
            return new ArrayList<AiCompanionVO.RagSourceVO>();
        }
    }

    private TutorSessionVO toSessionVO(BizAiTutorSession session) {
        TutorSessionVO vo = new TutorSessionVO();
        vo.setSessionId(session.getSessionId());
        vo.setCardId(session.getCardId());
        vo.setSubjectId(session.getSubjectId());
        vo.setTitle(session.getTitle());
        vo.setMode(session.getMode());
        vo.setMessageCount(session.getMessageCount() == null ? 0 : session.getMessageCount());
        vo.setLastActiveAt(session.getLastActiveAt());
        vo.setCreateTime(session.getCreateTime());
        return vo;
    }

    private TutorMessageVO toMessageVO(BizAiTutorMessage message) {
        TutorMessageVO vo = new TutorMessageVO();
        vo.setMessageId(message.getMessageId());
        vo.setSessionId(message.getSessionId());
        vo.setRole(message.getRole());
        vo.setContent(message.getContent());
        vo.setRagSources(parseSources(message.getRagSourcesJson()));
        vo.setModelName(message.getModelName());
        vo.setTokenUsed(message.getTokenUsed() == null ? 0 : message.getTokenUsed());
        vo.setCreateTime(message.getCreateTime());
        return vo;
    }
}
