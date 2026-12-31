package com.card.learn.module.ai.discussion.service.impl;

import com.card.learn.common.exception.BusinessException;
import com.card.learn.infrastructure.ai.LlmChatRequest;
import com.card.learn.infrastructure.ai.LlmChatResponse;
import com.card.learn.module.ai.discussion.model.dto.DiscussionToCardsDTO;
import com.card.learn.module.ai.discussion.model.entity.BizAiDiscussionMessage;
import com.card.learn.module.ai.discussion.model.entity.BizAiDiscussionSession;
import com.card.learn.module.ai.discussion.model.vo.DiscussionToCardsVO;
import com.card.learn.module.ai.discussion.support.DiscussionPromptSupport;
import com.card.learn.module.ai.model.dto.AiCardDTO;
import com.card.learn.module.ai.service.AiQuotaService;
import com.card.learn.module.ai.service.IAiModelGatewayService;
import com.card.learn.module.ai.support.AiCardJsonParser;
import com.card.learn.module.ai.support.AiCardPersistSupport;
import com.card.learn.module.ai.support.AiCompanionCacheSupport;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.function.Function;

/**
 * 多 AI 圆桌讨论一键提炼知识闪卡组件
 */
@Component
@RequiredArgsConstructor
public class AiDiscussionCardExtractHelper {

    private static final String SCENE_CONVERT = "CONVERT";

    private final IAiModelGatewayService gatewayService;
    private final AiQuotaService aiQuotaService;
    private final AiCompanionCacheSupport cacheSupport;
    private final AiCardJsonParser cardJsonParser;
    private final AiCardPersistSupport cardPersistSupport;

    @Transactional(rollbackFor = Exception.class)
    public DiscussionToCardsVO extractCards(Long userId,
                                            BizAiDiscussionSession session,
                                            List<BizAiDiscussionMessage> history,
                                            DiscussionToCardsDTO dto) {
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
}
