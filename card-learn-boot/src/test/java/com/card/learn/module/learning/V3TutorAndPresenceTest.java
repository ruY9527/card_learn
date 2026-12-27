package com.card.learn.module.learning;

import com.card.learn.common.exception.BusinessException;
import com.card.learn.infrastructure.ai.LlmChatRequest;
import com.card.learn.infrastructure.ai.LlmRuntimeConfig;
import com.card.learn.infrastructure.ai.OpenAiCompatibleClient;
import com.card.learn.infrastructure.security.SecurityUtils;
import com.card.learn.infrastructure.web.RateLimitSupport;
import com.card.learn.module.ai.model.entity.BizAiUsageLog;
import com.card.learn.module.ai.service.AiConfigService;
import com.card.learn.module.ai.service.AiQuotaService;
import com.card.learn.module.ai.service.IBizAiUsageLogService;
import com.card.learn.module.ai.support.AiCompanionCacheSupport;
import com.card.learn.module.ai.support.RagContextRetriever;
import com.card.learn.module.ai.tutor.mapper.BizAiTutorMessageMapper;
import com.card.learn.module.ai.tutor.mapper.BizAiTutorSessionMapper;
import com.card.learn.module.ai.tutor.model.dto.TutorMessageSendDTO;
import com.card.learn.module.ai.tutor.model.entity.BizAiTutorMessage;
import com.card.learn.module.ai.tutor.model.entity.BizAiTutorSession;
import com.card.learn.module.ai.tutor.model.vo.TutorReplyVO;
import com.card.learn.module.ai.tutor.service.impl.AiTutorServiceImpl;
import com.card.learn.module.ai.tutor.support.TutorContextBuilder;
import com.card.learn.module.community.mapper.BizStudyGroupMemberMapper;
import com.card.learn.module.community.model.vo.GroupCheerVO;
import com.card.learn.module.community.model.vo.GroupPresenceVO;
import com.card.learn.module.community.service.IBizFeedbackService;
import com.card.learn.module.community.support.StudyGroupPresenceSupport;
import com.card.learn.module.content.service.IBizCardDraftService;
import com.card.learn.module.content.service.IBizCardService;
import com.card.learn.module.content.service.IBizKnowledgeEdgeService;
import com.card.learn.module.incentive.model.entity.BizUserDailyCount;
import com.card.learn.module.incentive.service.IBizUserDailyCountService;
import com.card.learn.module.learning.model.entity.BizUserLearningProfile;
import com.card.learn.module.learning.service.IBizFocusSessionService;
import com.card.learn.module.learning.service.IBizUserLearningProfileService;
import com.card.learn.module.ops.model.vo.OpsOverviewVO;
import com.card.learn.module.ops.service.impl.OpsOverviewServiceImpl;
import com.card.learn.module.system.service.ISysRequestLogService;
import com.card.learn.module.system.service.ISysUserService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * v3.0 回归单测：会话防越权、10 轮上下文截断、Redis 不可用降级与运营统计聚合
 */
@ExtendWith(MockitoExtension.class)
class V3TutorAndPresenceTest {

    @Mock private BizAiTutorSessionMapper sessionMapper;
    @Mock private BizAiTutorMessageMapper messageMapper;
    @Mock private IBizCardService cardService;
    @Mock private AiConfigService aiConfigService;
    @Mock private AiQuotaService aiQuotaService;
    @Mock private OpenAiCompatibleClient llmClient;
    @Mock private AiCompanionCacheSupport cacheSupport;
    @Mock private RagContextRetriever ragContextRetriever;
    @Mock private StringRedisTemplate stringRedisTemplate;
    @Mock private ValueOperations<String, String> valueOperations;
    @Mock private ISysUserService sysUserService;
    @Mock private BizStudyGroupMemberMapper memberMapper;
    @Mock private SecurityUtils securityUtils;
    @Mock private IBizUserDailyCountService dailyCountService;
    @Mock private IBizFocusSessionService focusSessionService;
    @Mock private IBizUserLearningProfileService learningProfileService;
    @Mock private IBizAiUsageLogService aiUsageLogService;
    @Mock private IBizCardDraftService cardDraftService;
    @Mock private IBizKnowledgeEdgeService knowledgeEdgeService;
    @Mock private IBizFeedbackService feedbackService;
    @Mock private ISysRequestLogService sysRequestLogService;
    @Mock private RateLimitSupport rateLimitSupport;

    private AiTutorServiceImpl tutorService() {
        return new AiTutorServiceImpl(sessionMapper, messageMapper, cardService, aiConfigService,
                aiQuotaService, llmClient, cacheSupport, ragContextRetriever,
                new TutorContextBuilder(), new ObjectMapper());
    }

    private BizAiTutorSession foreignSession() {
        BizAiTutorSession s = new BizAiTutorSession();
        s.setSessionId(99L);
        s.setUserId(2L);
        s.setMode("SOCRATIC");
        s.setTitle("他人会话");
        return s;
    }

    // ---------- 1. 会话防越权 (IDOR) ----------

    @Test
    void listMessagesRejectsForeignSession() {
        when(sessionMapper.selectById(99L)).thenReturn(foreignSession());
        assertThrows(BusinessException.class, () -> tutorService().listMessages(1L, 99L));
    }

    @Test
    void deleteSessionRejectsForeignSession() {
        when(sessionMapper.selectById(99L)).thenReturn(foreignSession());
        assertThrows(BusinessException.class, () -> tutorService().deleteSession(1L, 99L));
        verify(messageMapper, never()).delete(any());
    }

    @Test
    void sendMessageRejectsForeignSessionBeforePersisting() {
        when(sessionMapper.selectById(99L)).thenReturn(foreignSession());
        TutorMessageSendDTO dto = new TutorMessageSendDTO();
        dto.setContent("越权追问");
        assertThrows(BusinessException.class, () -> tutorService().sendMessage(1L, 99L, dto));
        verify(messageMapper, never()).insert(any());
    }

    // ---------- 2. 10 轮上下文截断 ----------

    @Test
    void recentTurnsTruncateToTenRounds() {
        List<BizAiTutorMessage> history = new ArrayList<BizAiTutorMessage>();
        for (int i = 1; i <= 24; i++) {
            BizAiTutorMessage m = new BizAiTutorMessage();
            m.setRole(i % 2 == 1 ? "user" : "assistant");
            m.setContent("历史消息-" + i);
            history.add(m);
        }
        List<LlmChatRequest.Message> turns = new TutorContextBuilder().buildRecentTurns(history, "当前追问");
        assertEquals(TutorContextBuilder.MAX_MESSAGES, turns.size());
        assertEquals("user", turns.get(0).getRole());
        assertEquals("当前追问", turns.get(turns.size() - 1).getContent());
        assertTrue(turns.size() <= TutorContextBuilder.MAX_TURNS * 2 - 1);
    }

    @Test
    void aiUnconfiguredDegradesGracefullyWithExplicitReason() {
        BizAiTutorSession own = new BizAiTutorSession();
        own.setSessionId(11L);
        own.setUserId(1L);
        own.setMode("SOCRATIC");
        when(sessionMapper.selectById(11L)).thenReturn(own);
        when(messageMapper.selectList(any())).thenReturn(new ArrayList<BizAiTutorMessage>());
        when(aiConfigService.getRequiredRuntimeConfig()).thenThrow(new BusinessException("AI 未配置"));
        when(aiQuotaService.getQuotaInfo(1L)).thenReturn(new com.card.learn.module.ai.model.vo.AiQuotaVO());

        TutorMessageSendDTO dto = new TutorMessageSendDTO();
        dto.setContent("为什么不从 1 开始？");
        TutorReplyVO reply = tutorService().sendMessage(1L, 11L, dto);
        assertTrue(reply.getDegraded());
        assertTrue(reply.getAssistantMessage().getContent().contains("AI 私教暂不可用"));
        verify(llmClient, never()).chat(any(), any());
    }

    // ---------- 3. Redis 不可用降级 ----------

    @Test
    void presenceDegradesToEmptyListWhenRedisUnavailable() {
        when(memberMapper.selectCount(any())).thenReturn(1L);
        when(stringRedisTemplate.keys(anyString())).thenThrow(new RuntimeException("Redis down"));
        StudyGroupPresenceSupport support = new StudyGroupPresenceSupport(
                stringRedisTemplate, new ObjectMapper(), sysUserService, memberMapper);
        GroupPresenceVO vo = support.listPresence(1L, 10L);
        assertEquals(0, vo.getFocusingCount());
        assertTrue(vo.getMembers().isEmpty());
    }

    @Test
    void cheerDegradesWithMessageWhenRedisUnavailable() {
        when(memberMapper.selectCount(any())).thenReturn(1L);
        when(stringRedisTemplate.opsForValue()).thenThrow(new RuntimeException("Redis down"));
        StudyGroupPresenceSupport support = new StudyGroupPresenceSupport(
                stringRedisTemplate, new ObjectMapper(), sysUserService, memberMapper);
        GroupCheerVO vo = support.cheer(1L, 10L, 2L);
        assertFalse(vo.isCounted());
        assertTrue(vo.getMessage().contains("实时服务暂不可用"));
    }

    // ---------- 4. 运营统计聚合 ----------

    @Test
    void opsOverviewAggregatesActiveAlgorithmAiAndBacklog() {
        when(securityUtils.isAdmin()).thenReturn(true);

        BizUserDailyCount d1 = new BizUserDailyCount();
        d1.setUserId(1L);
        d1.setLearnCount(3);
        BizUserDailyCount d2 = new BizUserDailyCount();
        d2.setUserId(2L);
        d2.setLearnCount(2);
        List<BizUserDailyCount> daily = new ArrayList<BizUserDailyCount>();
        daily.add(d1);
        daily.add(d2);
        when(dailyCountService.list(any())).thenReturn(daily);
        when(focusSessionService.count(any())).thenReturn(4L);

        BizUserLearningProfile p1 = new BizUserLearningProfile();
        p1.setSchedulerAlgorithm("FSRS");
        p1.setFsrsCalibratedAt(LocalDateTime.now());
        BizUserLearningProfile p2 = new BizUserLearningProfile();
        p2.setSchedulerAlgorithm("FSRS");
        BizUserLearningProfile p3 = new BizUserLearningProfile();
        p3.setSchedulerAlgorithm("SM2");
        List<BizUserLearningProfile> profiles = new ArrayList<BizUserLearningProfile>();
        profiles.add(p1);
        profiles.add(p2);
        profiles.add(p3);
        when(learningProfileService.list()).thenReturn(profiles);

        BizAiUsageLog ok1 = new BizAiUsageLog();
        ok1.setCreateTime(LocalDateTime.now());
        ok1.setSuccess(1);
        ok1.setTotalTokens(100);
        BizAiUsageLog ok2 = new BizAiUsageLog();
        ok2.setCreateTime(LocalDateTime.now());
        ok2.setSuccess(1);
        ok2.setTotalTokens(200);
        BizAiUsageLog fail = new BizAiUsageLog();
        fail.setCreateTime(LocalDateTime.now());
        fail.setSuccess(0);
        fail.setErrorMsg("timeout");
        fail.setTotalTokens(50);
        List<BizAiUsageLog> logs = new ArrayList<BizAiUsageLog>();
        logs.add(ok1);
        logs.add(ok2);
        logs.add(fail);
        when(aiUsageLogService.list(any())).thenReturn(logs);

        when(cardDraftService.count(any())).thenReturn(2L);
        when(knowledgeEdgeService.count(any())).thenReturn(1L);
        when(feedbackService.count(any())).thenReturn(3L);

        OpsOverviewServiceImpl service = new OpsOverviewServiceImpl(securityUtils, dailyCountService,
                focusSessionService, learningProfileService, aiUsageLogService, cardDraftService,
                knowledgeEdgeService, feedbackService, sysRequestLogService, rateLimitSupport);
        OpsOverviewVO vo = service.getOverview();

        assertEquals(2, vo.getActive().getDau());
        assertEquals(5, vo.getActive().getTodaySwipeCount());
        assertEquals(4, vo.getActive().getTodayFocusCount());
        assertEquals(2, vo.getAlgorithm().getFsrsUsers());
        assertEquals(1, vo.getAlgorithm().getSm2Users());
        assertEquals(1, vo.getAlgorithm().getCalibratedUsers());
        assertEquals(66.67, vo.getAlgorithm().getFsrsPercent());
        assertEquals(3, vo.getAi().getLast7DaysCalls());
        assertEquals(350L, vo.getAi().getLast7DaysTokens());
        assertEquals(1, vo.getAi().getLast7DaysFailedOrDegraded());
        assertEquals(33.33, vo.getAi().getFailureDegradeRatePercent());
        assertEquals(6, vo.getBacklog().getTotalPending());
        assertEquals(LocalDate.now().toString(), vo.getAi().getDailyUsage().get(0).getDate());
    }
}
