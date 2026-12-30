package com.card.learn.module.ai.discussion.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.card.learn.common.exception.BusinessException;
import com.card.learn.infrastructure.ai.LlmChatRequest;
import com.card.learn.infrastructure.ai.LlmChatResponse;
import com.card.learn.module.ai.discussion.converter.AiDiscussionConverter;
import com.card.learn.module.ai.discussion.mapper.BizAiDiscussionMessageMapper;
import com.card.learn.module.ai.discussion.mapper.BizAiDiscussionSessionMapper;
import com.card.learn.module.ai.discussion.model.dto.ArenaCompareDTO;
import com.card.learn.module.ai.discussion.model.dto.DiscussionCreateDTO;
import com.card.learn.module.ai.discussion.model.dto.DiscussionInterjectDTO;
import com.card.learn.module.ai.discussion.model.dto.DiscussionParticipantDTO;
import com.card.learn.module.ai.discussion.model.dto.DiscussionToCardsDTO;
import com.card.learn.module.ai.discussion.model.entity.BizAiDiscussionMessage;
import com.card.learn.module.ai.discussion.model.entity.BizAiDiscussionSession;
import com.card.learn.module.ai.discussion.model.vo.ArenaCompareVO;
import com.card.learn.module.ai.discussion.model.vo.DiscussionDetailVO;
import com.card.learn.module.ai.discussion.model.vo.DiscussionMessageVO;
import com.card.learn.module.ai.discussion.model.vo.DiscussionSessionVO;
import com.card.learn.module.ai.discussion.model.vo.DiscussionToCardsVO;
import com.card.learn.module.ai.discussion.model.vo.DiscussionTurnResultVO;
import com.card.learn.module.ai.discussion.service.IAiDiscussionService;
import com.card.learn.module.ai.discussion.support.DiscussionPromptSupport;
import com.card.learn.module.ai.model.dto.AiAdvancedPolicyDTO;
import com.card.learn.module.ai.model.dto.AiCardDTO;
import com.card.learn.module.ai.service.AiConfigService;
import com.card.learn.module.ai.service.AiQuotaService;
import com.card.learn.module.ai.service.IAiModelGatewayService;
import com.card.learn.module.ai.support.AiCardJsonParser;
import com.card.learn.module.ai.support.AiCardPersistSupport;
import com.card.learn.module.ai.support.AiCompanionCacheSupport;
import com.card.learn.module.ai.tutor.support.TutorContextBuilder;
import com.card.learn.module.content.model.entity.BizCard;
import com.card.learn.module.content.service.IBizCardService;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.ThreadFactory;
import java.util.function.Function;

/**
 * v7.0 多 AI 自主协同圆桌对话 & 双模型竞技场服务实现
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AiDiscussionServiceImpl implements IAiDiscussionService {

    private static final String SCENE_MULTI_AGENT = "MULTI_AGENT";
    private static final String SCENE_ARENA = "ARENA";
    private static final String SCENE_SUMMARY = "SUMMARY";
    private static final String SCENE_CONVERT = "CONVERT";

    private static final String STATUS_IDLE = "IDLE";
    private static final String STATUS_RUNNING = "RUNNING";
    private static final String STATUS_COMPLETED = "COMPLETED";

    private static final int TOPIC_MAX = 2000;
    private static final int TITLE_MAX = 140;

    private final BizAiDiscussionSessionMapper sessionMapper;
    private final BizAiDiscussionMessageMapper messageMapper;
    private final IAiModelGatewayService gatewayService;
    private final AiConfigService aiConfigService;
    private final AiQuotaService aiQuotaService;
    private final AiCompanionCacheSupport cacheSupport;
    private final IBizCardService cardService;
    private final AiCardJsonParser cardJsonParser;
    private final AiCardPersistSupport cardPersistSupport;
    private final AiDiscussionConverter discussionConverter;
    private final ObjectMapper objectMapper;

    private final ExecutorService arenaExecutor = Executors.newFixedThreadPool(4, new ThreadFactory() {
        @Override
        public Thread newThread(Runnable r) {
            Thread t = new Thread(r, "ai-arena-worker");
            t.setDaemon(true);
            return t;
        }
    });

    @Override
    public List<DiscussionSessionVO> listSessions(Long userId) {
        requireUser(userId);
        List<BizAiDiscussionSession> list = sessionMapper.selectList(
                new LambdaQueryWrapper<BizAiDiscussionSession>()
                        .eq(BizAiDiscussionSession::getUserId, userId)
                        .orderByDesc(BizAiDiscussionSession::getLastActiveAt));
        List<DiscussionSessionVO> result = new ArrayList<DiscussionSessionVO>();
        if (list != null) {
            for (BizAiDiscussionSession item : list) {
                result.add(toSessionVO(item));
            }
        }
        return result;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public DiscussionDetailVO createSession(Long userId, DiscussionCreateDTO dto) {
        requireUser(userId);
        AiAdvancedPolicyDTO.DiscussionPolicy policy = requireDiscussionEnabled();
        if (dto == null || dto.getTopic() == null || dto.getTopic().trim().isEmpty()) {
            throw new BusinessException("请先输入讨论议题或题目内容");
        }
        String topic = dto.getTopic().trim();
        if (topic.length() > TOPIC_MAX) {
            throw new BusinessException("讨论议题长度不能超过 " + TOPIC_MAX + " 字");
        }

        String scriptCode = (dto.getScriptCode() == null || dto.getScriptCode().trim().isEmpty())
                ? "EXAM_TRIO" : dto.getScriptCode().trim().toUpperCase();
        List<DiscussionParticipantDTO> participants = resolveParticipants(dto.getParticipants(), scriptCode, policy);
        if (participants.size() < 2) {
            throw new BusinessException("多 AI 协同对话至少需要 2 位 AI 参与席位");
        }
        if (participants.size() > 4) {
            participants = new ArrayList<DiscussionParticipantDTO>(participants.subList(0, 4));
        }

        int maxRoundsLimit = Math.max(1, Math.min(8, policy.getMaxRoundsLimit()));
        int defaultRounds = Math.max(1, Math.min(maxRoundsLimit, policy.getDefaultRounds()));
        int maxRounds = dto.getMaxRounds() == null ? defaultRounds
                : Math.max(1, Math.min(maxRoundsLimit, dto.getMaxRounds()));

        Long subjectId = dto.getSubjectId();
        if (subjectId == null && dto.getCardId() != null) {
            BizCard card = cardService.getById(dto.getCardId());
            if (card != null) {
                subjectId = card.getSubjectId();
            }
        }

        String title = (dto.getTitle() != null && !dto.getTitle().trim().isEmpty())
                ? dto.getTitle().trim()
                : buildTitleFromTopic(topic);
        if (title.length() > TITLE_MAX) {
            title = title.substring(0, TITLE_MAX);
        }

        LocalDateTime now = LocalDateTime.now();
        BizAiDiscussionSession session = new BizAiDiscussionSession();
        session.setUserId(userId);
        session.setSessionType("ROUNDTABLE");
        session.setScriptCode(scriptCode);
        session.setTitle(title);
        session.setTopic(topic);
        session.setCardId(dto.getCardId());
        session.setSubjectId(subjectId);
        session.setParticipantsJson(serializeParticipants(participants));
        session.setMaxRounds(maxRounds);
        session.setCurrentRound(0);
        session.setNextSpeakerIndex(0);
        session.setStatus(STATUS_IDLE);
        session.setTotalTokens(0);
        session.setLastActiveAt(now);
        session.setCreateTime(now);
        sessionMapper.insert(session);

        DiscussionDetailVO detail = new DiscussionDetailVO();
        detail.setSession(toSessionVO(session));
        detail.setMessages(new ArrayList<DiscussionMessageVO>());
        return detail;
    }

    @Override
    public DiscussionDetailVO getSessionDetail(Long userId, Long discussionId) {
        BizAiDiscussionSession session = requireOwnedSession(userId, discussionId);
        DiscussionDetailVO detail = new DiscussionDetailVO();
        detail.setSession(toSessionVO(session));
        detail.setMessages(toMessageVOList(loadMessages(session.getDiscussionId())));
        return detail;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public DiscussionTurnResultVO nextTurn(Long userId, Long discussionId) {
        requireAiGlobalEnabled();
        AiAdvancedPolicyDTO.DiscussionPolicy policy = requireDiscussionEnabled();
        final BizAiDiscussionSession session = requireOwnedSession(userId, discussionId);

        List<DiscussionParticipantDTO> participants = parseParticipants(session.getParticipantsJson());
        if (participants.isEmpty()) {
            throw new BusinessException("当前圆桌未配置有效 AI 席位");
        }

        int currentRound = session.getCurrentRound() == null ? 0 : session.getCurrentRound();
        int maxRounds = session.getMaxRounds() == null ? 3 : session.getMaxRounds();
        int currentTotalTokens = session.getTotalTokens() == null ? 0 : session.getTotalTokens();
        int tokenLimit = Math.max(2000, policy.getMaxSessionTokens());

        if (STATUS_COMPLETED.equalsIgnoreCase(session.getStatus()) || currentRound >= maxRounds) {
            DiscussionTurnResultVO finishedVo = new DiscussionTurnResultVO();
            finishedVo.setSession(toSessionVO(session));
            finishedVo.setFinished(Boolean.TRUE);
            finishedVo.setFinishReason("已达到设定的最大讨论轮数（" + maxRounds + " 轮），可直接生成精讲总结或插话继续追问");
            finishedVo.setRemainingToday(aiQuotaService.getQuotaInfo(userId).getRemainingToday());
            return finishedVo;
        }
        if (currentTotalTokens >= tokenLimit) {
            session.setStatus(STATUS_COMPLETED);
            session.setLastActiveAt(LocalDateTime.now());
            sessionMapper.updateById(session);
            DiscussionTurnResultVO fuseVo = new DiscussionTurnResultVO();
            fuseVo.setSession(toSessionVO(session));
            fuseVo.setFinished(Boolean.TRUE);
            fuseVo.setFinishReason("本场圆桌已触发 Token 熔断保护阈值（" + tokenLimit + "），请直接点击「生成精讲总结」收尾");
            fuseVo.setRemainingToday(aiQuotaService.getQuotaInfo(userId).getRemainingToday());
            return fuseVo;
        }

        int quotaCost = Math.max(1, Math.min(5, policy.getQuotaCostPerTurn()));
        int consumedCount = consumeQuotaUnits(userId, quotaCost);
        if (consumedCount < quotaCost) {
            refundQuotaUnits(userId, consumedCount);
            throw new BusinessException("今日 AI 配额不足，无法继续推进下一位 AI 发言");
        }

        int speakerIdx = session.getNextSpeakerIndex() == null ? 0 : session.getNextSpeakerIndex();
        if (speakerIdx < 0 || speakerIdx >= participants.size()) {
            speakerIdx = 0;
        }
        final DiscussionParticipantDTO speaker = participants.get(speakerIdx);
        final int roundNo = currentRound + 1;
        final List<BizAiDiscussionMessage> history = loadMessages(session.getDiscussionId());
        final String cardContext = loadCardContext(session.getCardId());
        final List<LlmChatRequest.Message> promptMessages = DiscussionPromptSupport.buildSpeakerMessages(
                session, participants, speaker, history, cardContext, roundNo);

        long start = System.currentTimeMillis();
        IAiModelGatewayService.RoutedChatResult routed;
        try {
            routed = gatewayService.executeWithFallback(
                    SCENE_MULTI_AGENT,
                    speaker.getProfileId(),
                    false,
                    new Function<IAiModelGatewayService.ResolvedModelCandidate, LlmChatRequest>() {
                        @Override
                        public LlmChatRequest apply(IAiModelGatewayService.ResolvedModelCandidate cand) {
                            return LlmChatRequest.builder()
                                    .model(cand.getRuntimeConfig().getModel())
                                    .messages(promptMessages)
                                    .temperature(cand.getSceneTemperature())
                                    .maxTokens(cand.getSceneMaxTokens())
                                    .stream(Boolean.FALSE)
                                    .build();
                        }
                    });
        } catch (RuntimeException e) {
            refundQuotaUnits(userId, consumedCount);
            cacheSupport.recordUsage(userId, SCENE_MULTI_AGENT, session.getCardId(), speaker.getProfileId(), false,
                    null, null, System.currentTimeMillis() - start, false, false, e.getMessage());
            throw e;
        }

        LlmChatResponse resp = routed.getResponse();
        String reply = resp == null || resp.getContent() == null ? "" : resp.getContent().trim();
        if (reply.isEmpty()) {
            refundQuotaUnits(userId, consumedCount);
            throw new BusinessException("AI 返回内容为空，请重试");
        }
        int tokens = Math.max(0, resp.getTotalTokens());
        int latency = (int) Math.min(Integer.MAX_VALUE, Math.max(0L, routed.getLatencyMs()));

        cacheSupport.recordUsage(userId, SCENE_MULTI_AGENT, session.getCardId(), routed.getProfileId(),
                routed.isFallbackUsed(), routed.getModelName(), resp, routed.getLatencyMs(), false, true, null);

        BizAiDiscussionMessage msg = new BizAiDiscussionMessage();
        msg.setDiscussionId(session.getDiscussionId());
        msg.setRoundNo(roundNo);
        msg.setSpeakerType("AGENT");
        msg.setSpeakerName(speaker.getName());
        msg.setSpeakerRole(speaker.getRoleKey());
        msg.setProfileId(routed.getProfileId());
        msg.setModelName(routed.getModelName());
        msg.setContent(reply);
        msg.setTokenUsed(tokens);
        msg.setLatencyMs(latency);
        msg.setCreateTime(LocalDateTime.now());
        messageMapper.insert(msg);

        int nextSpeaker = speakerIdx + 1;
        int nextRound = currentRound;
        if (nextSpeaker >= participants.size()) {
            nextSpeaker = 0;
            nextRound = currentRound + 1;
        }
        int newTotalTokens = currentTotalTokens + tokens;
        boolean finished = nextRound >= maxRounds || newTotalTokens >= tokenLimit;
        String finishReason = null;
        if (nextRound >= maxRounds) {
            finishReason = "已完成全部 " + maxRounds + " 轮多 AI 讨论，可生成精讲总结或一键提炼复习闪卡";
        } else if (newTotalTokens >= tokenLimit) {
            finishReason = "已触发单会话 Token 熔断阈值（" + tokenLimit + "），建议总结收尾";
        }

        session.setCurrentRound(nextRound);
        session.setNextSpeakerIndex(nextSpeaker);
        session.setTotalTokens(newTotalTokens);
        session.setStatus(finished ? STATUS_COMPLETED : STATUS_RUNNING);
        session.setLastActiveAt(LocalDateTime.now());
        sessionMapper.updateById(session);

        DiscussionTurnResultVO result = new DiscussionTurnResultVO();
        result.setSession(toSessionVO(session));
        result.setMessage(toMessageVO(msg));
        result.setFallbackUsed(routed.isFallbackUsed());
        result.setFinished(finished);
        result.setFinishReason(finishReason);
        result.setRemainingToday(aiQuotaService.getQuotaInfo(userId).getRemainingToday());
        return result;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public DiscussionDetailVO interject(Long userId, Long discussionId, DiscussionInterjectDTO dto) {
        BizAiDiscussionSession session = requireOwnedSession(userId, discussionId);
        if (dto == null || dto.getContent() == null || dto.getContent().trim().isEmpty()) {
            throw new BusinessException("插话内容不能为空");
        }
        String content = dto.getContent().trim();
        if (content.length() > 1500) {
            throw new BusinessException("插话内容不能超过 1500 字");
        }

        int roundNo = Math.max(1, (session.getCurrentRound() == null ? 0 : session.getCurrentRound()) + 1);
        BizAiDiscussionMessage msg = new BizAiDiscussionMessage();
        msg.setDiscussionId(session.getDiscussionId());
        msg.setRoundNo(roundNo);
        msg.setSpeakerType("USER");
        msg.setSpeakerName("学习者");
        msg.setSpeakerRole("LEARNER");
        msg.setContent(content);
        msg.setTokenUsed(0);
        msg.setLatencyMs(0);
        msg.setCreateTime(LocalDateTime.now());
        messageMapper.insert(msg);

        AiAdvancedPolicyDTO.DiscussionPolicy policy = getDiscussionPolicySafe();
        int maxRoundsLimit = Math.max(1, Math.min(8, policy.getMaxRoundsLimit()));
        int currentRound = session.getCurrentRound() == null ? 0 : session.getCurrentRound();
        int maxRounds = session.getMaxRounds() == null ? 3 : session.getMaxRounds();
        if (dto.getExtraRounds() != null && dto.getExtraRounds() > 0) {
            maxRounds = Math.min(maxRoundsLimit, maxRounds + dto.getExtraRounds());
            session.setMaxRounds(maxRounds);
        } else if (currentRound >= maxRounds && maxRounds < maxRoundsLimit) {
            maxRounds = Math.min(maxRoundsLimit, currentRound + 1);
            session.setMaxRounds(maxRounds);
        }
        if (currentRound < maxRounds) {
            session.setStatus(STATUS_RUNNING);
        }
        session.setLastActiveAt(LocalDateTime.now());
        sessionMapper.updateById(session);

        return getSessionDetail(userId, discussionId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public DiscussionSessionVO summarize(Long userId, Long discussionId) {
        requireAiGlobalEnabled();
        BizAiDiscussionSession session = requireOwnedSession(userId, discussionId);
        List<BizAiDiscussionMessage> history = loadMessages(session.getDiscussionId());
        if (history.isEmpty()) {
            throw new BusinessException("当前圆桌尚无发言记录，请先推进至少 1 位 AI 发言");
        }
        if (!aiQuotaService.tryConsume(userId)) {
            throw new BusinessException("今日 AI 配额已用完，暂时无法生成精讲总结");
        }
        final List<LlmChatRequest.Message> messages = DiscussionPromptSupport.buildSummaryMessages(session, history);
        long start = System.currentTimeMillis();
        try {
            IAiModelGatewayService.RoutedChatResult routed = gatewayService.executeWithFallback(
                    SCENE_SUMMARY, null, false,
                    new Function<IAiModelGatewayService.ResolvedModelCandidate, LlmChatRequest>() {
                        @Override
                        public LlmChatRequest apply(IAiModelGatewayService.ResolvedModelCandidate cand) {
                            return LlmChatRequest.builder()
                                    .model(cand.getRuntimeConfig().getModel())
                                    .messages(messages)
                                    .temperature(0.3)
                                    .maxTokens(cand.getSceneMaxTokens() != null ? cand.getSceneMaxTokens() : 1536)
                                    .stream(Boolean.FALSE)
                                    .build();
                        }
                    });
            LlmChatResponse resp = routed.getResponse();
            String summary = resp == null || resp.getContent() == null ? "" : resp.getContent().trim();
            if (summary.isEmpty()) {
                aiQuotaService.refund(userId);
                throw new BusinessException("生成精讲总结返回为空");
            }
            int tokens = Math.max(0, resp.getTotalTokens());
            cacheSupport.recordUsage(userId, SCENE_SUMMARY, session.getCardId(), routed.getProfileId(),
                    routed.isFallbackUsed(), routed.getModelName(), resp, routed.getLatencyMs(), false, true, null);

            session.setSummaryText(summary);
            session.setTotalTokens((session.getTotalTokens() == null ? 0 : session.getTotalTokens()) + tokens);
            session.setLastActiveAt(LocalDateTime.now());
            sessionMapper.updateById(session);

            BizAiDiscussionMessage sumMsg = new BizAiDiscussionMessage();
            sumMsg.setDiscussionId(session.getDiscussionId());
            sumMsg.setRoundNo(Math.max(1, session.getCurrentRound() == null ? 1 : session.getCurrentRound()));
            sumMsg.setSpeakerType("SUMMARY");
            sumMsg.setSpeakerName("圆桌精讲总结官");
            sumMsg.setSpeakerRole("SUMMARY");
            sumMsg.setProfileId(routed.getProfileId());
            sumMsg.setModelName(routed.getModelName());
            sumMsg.setContent(summary);
            sumMsg.setTokenUsed(tokens);
            sumMsg.setLatencyMs((int) Math.min(Integer.MAX_VALUE, Math.max(0L, routed.getLatencyMs())));
            sumMsg.setCreateTime(LocalDateTime.now());
            messageMapper.insert(sumMsg);

            return toSessionVO(session);
        } catch (RuntimeException e) {
            aiQuotaService.refund(userId);
            cacheSupport.recordUsage(userId, SCENE_SUMMARY, session.getCardId(), null, false,
                    null, null, System.currentTimeMillis() - start, false, false, e.getMessage());
            throw e;
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public DiscussionToCardsVO extractCards(Long userId, Long discussionId, DiscussionToCardsDTO dto) {
        requireAiGlobalEnabled();
        BizAiDiscussionSession session = requireOwnedSession(userId, discussionId);
        List<BizAiDiscussionMessage> history = loadMessages(session.getDiscussionId());
        if (history.isEmpty()) {
            throw new BusinessException("当前圆桌尚无发言记录，请先开展讨论后再提炼闪卡");
        }
        if (!aiQuotaService.tryConsume(userId)) {
            throw new BusinessException("今日 AI 配额已用完，暂时无法提炼闪卡");
        }
        int maxCards = (dto != null && dto.getMaxCards() != null) ? dto.getMaxCards() : 3;
        final List<LlmChatRequest.Message> messages = DiscussionPromptSupport.buildExtractCardsMessages(
                session, history, maxCards);
        long start = System.currentTimeMillis();
        try {
            IAiModelGatewayService.RoutedChatResult routed = gatewayService.executeWithFallback(
                    SCENE_CONVERT, null, false,
                    new Function<IAiModelGatewayService.ResolvedModelCandidate, LlmChatRequest>() {
                        @Override
                        public LlmChatRequest apply(IAiModelGatewayService.ResolvedModelCandidate cand) {
                            return LlmChatRequest.builder()
                                    .model(cand.getRuntimeConfig().getModel())
                                    .messages(messages)
                                    .temperature(0.2)
                                    .maxTokens(2048)
                                    .stream(Boolean.FALSE)
                                    .build();
                        }
                    });
            LlmChatResponse resp = routed.getResponse();
            cacheSupport.recordUsage(userId, SCENE_CONVERT, session.getCardId(), routed.getProfileId(),
                    routed.isFallbackUsed(), routed.getModelName(), resp, routed.getLatencyMs(), false, true, null);

            List<AiCardDTO> cards = cardJsonParser.parseCards(resp == null ? "" : resp.getContent());
            if (cards.isEmpty()) {
                throw new BusinessException("未能从讨论内容中解析出有效闪卡");
            }
            for (AiCardDTO card : cards) {
                if (card.getDifficultyLevel() == null || card.getDifficultyLevel() < 1 || card.getDifficultyLevel() > 3) {
                    card.setDifficultyLevel(2);
                }
            }

            Long targetSubjectId = (dto != null && dto.getSubjectId() != null)
                    ? dto.getSubjectId() : session.getSubjectId();
            boolean shouldSaveDraft = dto == null || !Boolean.FALSE.equals(dto.getSaveAsDraft());
            boolean saved = false;
            if (shouldSaveDraft && targetSubjectId != null) {
                Map<String, Long> tagIdMap = cardPersistSupport.resolveTagIds(cards);
                cardPersistSupport.saveDraftCards(targetSubjectId, userId, cards, tagIdMap);
                saved = true;
            }

            DiscussionToCardsVO vo = new DiscussionToCardsVO();
            vo.setDiscussionId(session.getDiscussionId());
            vo.setSubjectId(targetSubjectId);
            vo.setSavedToDraft(saved);
            vo.setCardCount(cards.size());
            vo.setCards(cards);
            return vo;
        } catch (RuntimeException e) {
            aiQuotaService.refund(userId);
            cacheSupport.recordUsage(userId, SCENE_CONVERT, session.getCardId(), null, false,
                    null, null, System.currentTimeMillis() - start, false, false, e.getMessage());
            throw e;
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteSession(Long userId, Long discussionId) {
        BizAiDiscussionSession session = requireOwnedSession(userId, discussionId);
        messageMapper.delete(new LambdaQueryWrapper<BizAiDiscussionMessage>()
                .eq(BizAiDiscussionMessage::getDiscussionId, session.getDiscussionId()));
        sessionMapper.deleteById(session.getDiscussionId());
    }

    @Override
    public ArenaCompareVO compareArena(final Long userId, final ArenaCompareDTO dto) {
        requireUser(userId);
        requireAiGlobalEnabled();
        requireDiscussionEnabled();
        if (dto == null || dto.getPrompt() == null || dto.getPrompt().trim().isEmpty()) {
            throw new BusinessException("请输入需要双模型同题对比的问题");
        }
        final String prompt = dto.getPrompt().trim();
        if (prompt.length() > TOPIC_MAX) {
            throw new BusinessException("问题内容不能超过 " + TOPIC_MAX + " 字");
        }
        int consumed = consumeQuotaUnits(userId, 2);
        if (consumed < 2) {
            refundQuotaUnits(userId, consumed);
            throw new BusinessException("双模型竞技场需消耗 2 次今日配额，当前配额不足");
        }

        final String cardContext = loadCardContext(dto.getCardId());
        final String stageInstruction = TutorContextBuilder.buildStageInstruction(dto.getStageCode());
        final List<LlmChatRequest.Message> messages = new ArrayList<LlmChatRequest.Message>();
        StringBuilder sys = new StringBuilder("你是专业的学习辅导导师，请针对学习者的问题给出清晰、准确、直击考点的结构化解答。");
        if (stageInstruction != null && !stageInstruction.isEmpty()) {
            sys.append("\n").append(stageInstruction);
        }
        if (cardContext != null && !cardContext.isEmpty()) {
            sys.append("\n\n【关联知识点卡片】\n").append(cardContext);
        }
        messages.add(LlmChatRequest.Message.system(sys.toString()));
        messages.add(LlmChatRequest.Message.user(prompt));

        Future<ArenaCompareVO.SideResult> leftFuture = arenaExecutor.submit(new Callable<ArenaCompareVO.SideResult>() {
            @Override
            public ArenaCompareVO.SideResult call() {
                return runArenaSide(userId, dto.getCardId(), dto.getLeftProfileId(), messages);
            }
        });
        Future<ArenaCompareVO.SideResult> rightFuture = arenaExecutor.submit(new Callable<ArenaCompareVO.SideResult>() {
            @Override
            public ArenaCompareVO.SideResult call() {
                return runArenaSide(userId, dto.getCardId(), dto.getRightProfileId(), messages);
            }
        });

        ArenaCompareVO.SideResult left = awaitSide(leftFuture);
        ArenaCompareVO.SideResult right = awaitSide(rightFuture);
        if (!Boolean.TRUE.equals(left.getSuccess())) {
            aiQuotaService.refund(userId);
        }
        if (!Boolean.TRUE.equals(right.getSuccess())) {
            aiQuotaService.refund(userId);
        }

        ArenaCompareVO vo = new ArenaCompareVO();
        vo.setPrompt(prompt);
        vo.setLeft(left);
        vo.setRight(right);
        vo.setRemainingToday(aiQuotaService.getQuotaInfo(userId).getRemainingToday());
        return vo;
    }

    private ArenaCompareVO.SideResult runArenaSide(Long userId, Long cardId, Long profileId,
                                                   final List<LlmChatRequest.Message> messages) {
        ArenaCompareVO.SideResult side = new ArenaCompareVO.SideResult();
        side.setProfileId(profileId);
        long start = System.currentTimeMillis();
        try {
            IAiModelGatewayService.RoutedChatResult routed = gatewayService.executeWithFallback(
                    SCENE_ARENA, profileId, false,
                    new Function<IAiModelGatewayService.ResolvedModelCandidate, LlmChatRequest>() {
                        @Override
                        public LlmChatRequest apply(IAiModelGatewayService.ResolvedModelCandidate cand) {
                            return LlmChatRequest.builder()
                                    .model(cand.getRuntimeConfig().getModel())
                                    .messages(messages)
                                    .temperature(cand.getSceneTemperature())
                                    .maxTokens(cand.getSceneMaxTokens())
                                    .stream(Boolean.FALSE)
                                    .build();
                        }
                    });
            LlmChatResponse resp = routed.getResponse();
            cacheSupport.recordUsage(userId, SCENE_ARENA, cardId, routed.getProfileId(), routed.isFallbackUsed(),
                    routed.getModelName(), resp, routed.getLatencyMs(), false, true, null);
            side.setProfileId(routed.getProfileId());
            side.setProfileName(routed.getProfileName());
            side.setModelName(routed.getModelName());
            side.setContent(resp == null ? "" : resp.getContent());
            side.setTotalTokens(resp == null ? 0 : Math.max(0, resp.getTotalTokens()));
            side.setLatencyMs(routed.getLatencyMs());
            side.setFallbackUsed(routed.isFallbackUsed());
            side.setSuccess(Boolean.TRUE);
        } catch (Exception e) {
            long costMs = System.currentTimeMillis() - start;
            cacheSupport.recordUsage(userId, SCENE_ARENA, cardId, profileId, false,
                    null, null, costMs, false, false, e.getMessage());
            side.setSuccess(Boolean.FALSE);
            side.setLatencyMs(costMs);
            side.setTotalTokens(0);
            side.setErrorMsg(e.getMessage() == null ? "模型调用失败" : e.getMessage());
        }
        return side;
    }

    private ArenaCompareVO.SideResult awaitSide(Future<ArenaCompareVO.SideResult> future) {
        try {
            return future.get();
        } catch (Exception e) {
            ArenaCompareVO.SideResult err = new ArenaCompareVO.SideResult();
            err.setSuccess(Boolean.FALSE);
            err.setErrorMsg("并发调用中断: " + e.getMessage());
            err.setTotalTokens(0);
            err.setLatencyMs(0L);
            return err;
        }
    }

    private List<DiscussionParticipantDTO> resolveParticipants(
            List<DiscussionParticipantDTO> requested,
            String scriptCode,
            AiAdvancedPolicyDTO.DiscussionPolicy policy) {
        List<DiscussionParticipantDTO> result = new ArrayList<DiscussionParticipantDTO>();
        if (requested != null && !requested.isEmpty()) {
            for (DiscussionParticipantDTO p : requested) {
                if (p == null || p.getName() == null || p.getName().trim().isEmpty()) {
                    continue;
                }
                DiscussionParticipantDTO copy = new DiscussionParticipantDTO();
                copy.setName(p.getName().trim());
                copy.setRoleKey(p.getRoleKey() == null ? "AGENT" : p.getRoleKey().trim());
                copy.setPersonaPrompt(p.getPersonaPrompt() == null ? "" : p.getPersonaPrompt().trim());
                copy.setProfileId(p.getProfileId());
                copy.setModelLabel(p.getModelLabel());
                result.add(copy);
            }
            if (!result.isEmpty()) {
                return result;
            }
        }
        if (policy.getScripts() != null) {
            AiAdvancedPolicyDTO.DiscussionScriptItem matched = null;
            for (AiAdvancedPolicyDTO.DiscussionScriptItem s : policy.getScripts()) {
                if (s != null && scriptCode.equalsIgnoreCase(s.getCode())) {
                    matched = s;
                    break;
                }
            }
            if (matched == null && !policy.getScripts().isEmpty()) {
                matched = policy.getScripts().get(0);
            }
            if (matched != null && matched.getRoles() != null) {
                for (AiAdvancedPolicyDTO.DiscussionRoleTemplate r : matched.getRoles()) {
                    DiscussionParticipantDTO dto = new DiscussionParticipantDTO();
                    dto.setName(r.getName());
                    dto.setRoleKey(r.getRoleKey());
                    dto.setPersonaPrompt(r.getPersonaPrompt());
                    dto.setProfileId(r.getDefaultProfileId());
                    result.add(dto);
                }
            }
        }
        return result;
    }

    private String loadCardContext(Long cardId) {
        if (cardId == null) {
            return "";
        }
        BizCard card = cardService.getById(cardId);
        if (card == null) {
            return "";
        }
        StringBuilder sb = new StringBuilder();
        if (card.getFrontContent() != null && !card.getFrontContent().trim().isEmpty()) {
            sb.append("正面问题：").append(card.getFrontContent().trim()).append("\n");
        }
        if (card.getBackContent() != null && !card.getBackContent().trim().isEmpty()) {
            sb.append("参考答案：").append(card.getBackContent().trim());
        }
        return sb.toString();
    }

    private void requireUser(Long userId) {
        if (userId == null) {
            throw new BusinessException("请先登录");
        }
    }

    private void requireAiGlobalEnabled() {
        if (!aiConfigService.getRuntimeConfig().isEnabled()) {
            throw new BusinessException("AI 功能未开启，请联系管理员在系统设置中启用");
        }
    }

    private AiAdvancedPolicyDTO.DiscussionPolicy requireDiscussionEnabled() {
        AiAdvancedPolicyDTO.DiscussionPolicy policy = getDiscussionPolicySafe();
        if (!policy.isEnabled()) {
            throw new BusinessException("管理员已关闭多 AI 协同对话与竞技场功能");
        }
        return policy;
    }

    private AiAdvancedPolicyDTO.DiscussionPolicy getDiscussionPolicySafe() {
        AiAdvancedPolicyDTO policy = gatewayService.getPolicy();
        if (policy != null && policy.getDiscussionPolicy() != null) {
            return policy.getDiscussionPolicy();
        }
        return new AiAdvancedPolicyDTO().getDiscussionPolicy();
    }

    private BizAiDiscussionSession requireOwnedSession(Long userId, Long discussionId) {
        requireUser(userId);
        if (discussionId == null) {
            throw new BusinessException("协同会话不存在或无权访问");
        }
        BizAiDiscussionSession session = sessionMapper.selectById(discussionId);
        if (session == null || !userId.equals(session.getUserId())) {
            throw new BusinessException("协同会话不存在或无权访问");
        }
        return session;
    }

    private List<BizAiDiscussionMessage> loadMessages(Long discussionId) {
        List<BizAiDiscussionMessage> list = messageMapper.selectList(
                new LambdaQueryWrapper<BizAiDiscussionMessage>()
                        .eq(BizAiDiscussionMessage::getDiscussionId, discussionId)
                        .orderByAsc(BizAiDiscussionMessage::getMessageId));
        return list == null ? new ArrayList<BizAiDiscussionMessage>() : list;
    }

    private int consumeQuotaUnits(Long userId, int count) {
        int consumed = 0;
        for (int i = 0; i < count; i++) {
            if (!aiQuotaService.tryConsume(userId)) {
                break;
            }
            consumed++;
        }
        return consumed;
    }

    private void refundQuotaUnits(Long userId, int count) {
        for (int i = 0; i < count; i++) {
            aiQuotaService.refund(userId);
        }
    }

    private String serializeParticipants(List<DiscussionParticipantDTO> list) {
        try {
            return objectMapper.writeValueAsString(list);
        } catch (Exception e) {
            return "[]";
        }
    }

    private List<DiscussionParticipantDTO> parseParticipants(String json) {
        if (json == null || json.trim().isEmpty()) {
            return new ArrayList<DiscussionParticipantDTO>();
        }
        try {
            List<DiscussionParticipantDTO> list = objectMapper.readValue(
                    json, new TypeReference<List<DiscussionParticipantDTO>>() {});
            return list == null ? new ArrayList<DiscussionParticipantDTO>() : list;
        } catch (Exception e) {
            return new ArrayList<DiscussionParticipantDTO>();
        }
    }

    private String buildTitleFromTopic(String topic) {
        String singleLine = topic.replaceAll("[\\r\\n]+", " ").trim();
        return singleLine.length() > 36 ? singleLine.substring(0, 36) + "..." : singleLine;
    }

    private DiscussionSessionVO toSessionVO(BizAiDiscussionSession entity) {
        return discussionConverter.toSessionVO(entity, parseParticipants(entity.getParticipantsJson()));
    }

    private DiscussionMessageVO toMessageVO(BizAiDiscussionMessage entity) {
        return discussionConverter.toMessageVO(entity);
    }

    private List<DiscussionMessageVO> toMessageVOList(List<BizAiDiscussionMessage> entities) {
        List<DiscussionMessageVO> list = discussionConverter.toMessageVOList(entities);
        return list == null ? new ArrayList<DiscussionMessageVO>() : list;
    }
}
