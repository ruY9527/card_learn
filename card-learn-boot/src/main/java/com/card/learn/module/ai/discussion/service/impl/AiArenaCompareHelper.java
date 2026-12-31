package com.card.learn.module.ai.discussion.service.impl;

import com.card.learn.common.exception.BusinessException;
import com.card.learn.infrastructure.ai.LlmChatRequest;
import com.card.learn.infrastructure.ai.LlmChatResponse;
import com.card.learn.module.ai.discussion.model.dto.ArenaCompareDTO;
import com.card.learn.module.ai.discussion.model.vo.ArenaCompareVO;
import com.card.learn.module.ai.discussion.support.AiDiscussionParticipantSupport;
import com.card.learn.module.ai.service.AiQuotaService;
import com.card.learn.module.ai.service.IAiModelGatewayService;
import com.card.learn.module.ai.support.AiCompanionCacheSupport;
import com.card.learn.module.ai.tutor.support.TutorContextBuilder;
import com.card.learn.module.content.service.IBizCardService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.ThreadFactory;
import java.util.function.Function;

/**
 * 双模型同题竞技场并发执行组件
 */
@Component
@RequiredArgsConstructor
public class AiArenaCompareHelper {

    private static final String SCENE_ARENA = "ARENA";
    private static final int TOPIC_MAX = 2000;

    private final IAiModelGatewayService gatewayService;
    private final AiQuotaService aiQuotaService;
    private final AiCompanionCacheSupport cacheSupport;
    private final IBizCardService cardService;

    private final ExecutorService arenaExecutor = Executors.newFixedThreadPool(4, new ThreadFactory() {
        @Override
        public Thread newThread(Runnable r) {
            Thread t = new Thread(r, "ai-arena-worker");
            t.setDaemon(true);
            return t;
        }
    });

    public ArenaCompareVO compareArena(final Long userId, final ArenaCompareDTO dto) {
        if (dto == null || dto.getPrompt() == null || dto.getPrompt().trim().isEmpty()) {
            throw new BusinessException("请输入需要双模型同题对比的问题");
        }
        final String prompt = dto.getPrompt().trim();
        if (prompt.length() > TOPIC_MAX) {
            throw new BusinessException("问题内容不能超过 " + TOPIC_MAX + " 字");
        }
        int consumed = 0;
        for (int i = 0; i < 2; i++) {
            if (!aiQuotaService.tryConsume(userId)) {
                break;
            }
            consumed++;
        }
        if (consumed < 2) {
            for (int i = 0; i < consumed; i++) {
                aiQuotaService.refund(userId);
            }
            throw new BusinessException("双模型竞技场需消耗 2 次今日配额，当前配额不足");
        }

        final String cardContext = AiDiscussionParticipantSupport.loadCardContext(cardService, dto.getCardId());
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
}
