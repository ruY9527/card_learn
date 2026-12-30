package com.card.learn.module.ai;

import com.card.learn.common.exception.BusinessException;
import com.card.learn.infrastructure.ai.LlmChatRequest;
import com.card.learn.infrastructure.ai.LlmChatResponse;
import com.card.learn.infrastructure.ai.LlmRuntimeConfig;
import com.card.learn.infrastructure.ai.OpenAiCompatibleClient;
import com.card.learn.infrastructure.security.SecurityUtils;
import com.card.learn.module.ai.converter.AiModelProfileConverter;
import com.card.learn.module.ai.discussion.converter.AiDiscussionConverter;
import com.card.learn.module.ai.discussion.model.dto.DiscussionParticipantDTO;
import com.card.learn.module.ai.discussion.model.entity.BizAiDiscussionMessage;
import com.card.learn.module.ai.discussion.model.entity.BizAiDiscussionSession;
import com.card.learn.module.ai.discussion.model.vo.DiscussionMessageVO;
import com.card.learn.module.ai.discussion.model.vo.DiscussionSessionVO;
import com.card.learn.module.ai.discussion.support.DiscussionPromptSupport;
import com.card.learn.module.ai.model.vo.AiModelProfileVO;
import com.card.learn.module.ai.tutor.converter.AiTutorConverter;
import com.card.learn.module.ai.tutor.model.entity.BizAiTutorSession;
import com.card.learn.module.ai.tutor.model.vo.TutorSessionVO;
import com.card.learn.module.ai.mapper.BizAiModelProfileMapper;
import com.card.learn.module.ai.mapper.BizAiUsageLogMapper;
import com.card.learn.module.ai.model.entity.BizAiModelProfile;
import com.card.learn.module.ai.model.entity.BizAiUsageLog;
import com.card.learn.module.ai.model.vo.AiModelAnalyticsVO;
import com.card.learn.module.ai.service.AiConfigService;
import com.card.learn.module.ai.service.IAiModelGatewayService;
import com.card.learn.module.ai.service.impl.AiModelGatewayServiceImpl;
import com.card.learn.module.ai.tutor.model.entity.BizAiTutorMessage;
import com.card.learn.module.ai.tutor.support.TutorContextBuilder;
import com.card.learn.module.system.service.ISysConfigService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentMatchers;
import org.mockito.Mockito;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.Function;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

/**
 * v7.0 多模型网关路由故障转移、三级上下文记忆与多 AI 圆桌视角映射单元测试
 */
class AiModelGatewayAndDiscussionTest {

    @Test
    void shouldFailoverToFallbackProfileWhenPrimaryFails() {
        BizAiModelProfileMapper profileMapper = Mockito.mock(BizAiModelProfileMapper.class);
        BizAiUsageLogMapper usageLogMapper = Mockito.mock(BizAiUsageLogMapper.class);
        ISysConfigService sysConfigService = Mockito.mock(ISysConfigService.class);
        AiConfigService aiConfigService = Mockito.mock(AiConfigService.class);
        OpenAiCompatibleClient llmClient = Mockito.mock(OpenAiCompatibleClient.class);

        BizAiModelProfile primary = buildProfile(1L, "DeepSeek-主", "https://api.deepseek.com/v1", "sk-1", "deepseek-chat", 1, 1);
        BizAiModelProfile backup = buildProfile(2L, "Qwen-备", "https://dashscope.aliyuncs.com/compatible-mode/v1", "sk-2", "qwen-plus", 2, 0);

        when(profileMapper.selectList(any())).thenReturn(Arrays.asList(primary, backup));
        when(aiConfigService.getRuntimeConfig()).thenReturn(LlmRuntimeConfig.builder().enabled(true).build());
        when(sysConfigService.getConfigValue(IAiModelGatewayService.POLICY_CONFIG_KEY)).thenReturn(null);

        when(llmClient.chat(ArgumentMatchers.argThat(cfg -> cfg != null && "deepseek-chat".equals(cfg.getModel())), any()))
                .thenThrow(new BusinessException("429 Rate Limit"));
        when(llmClient.chat(ArgumentMatchers.argThat(cfg -> cfg != null && "qwen-plus".equals(cfg.getModel())), any()))
                .thenReturn(LlmChatResponse.builder().content("备用模型解答成功").model("qwen-plus").totalTokens(128).build());

        AiModelGatewayServiceImpl gateway = new AiModelGatewayServiceImpl(
                profileMapper, usageLogMapper, sysConfigService, aiConfigService, llmClient,
                Mockito.mock(SecurityUtils.class), new ObjectMapper());

        IAiModelGatewayService.RoutedChatResult result = gateway.executeWithFallback(
                "TUTOR", 1L, false,
                new Function<IAiModelGatewayService.ResolvedModelCandidate, LlmChatRequest>() {
                    @Override
                    public LlmChatRequest apply(IAiModelGatewayService.ResolvedModelCandidate cand) {
                        return LlmChatRequest.builder()
                                .model(cand.getRuntimeConfig().getModel())
                                .messages(Arrays.asList(LlmChatRequest.Message.user("什么是红黑树？")))
                                .build();
                    }
                });

        assertTrue(result.isFallbackUsed());
        assertEquals(Long.valueOf(2L), result.getProfileId());
        assertEquals("qwen-plus", result.getModelName());
        assertEquals("备用模型解答成功", result.getResponse().getContent());
    }

    @Test
    void shouldAggregateModelAnalyticsAndCost() {
        BizAiModelProfileMapper profileMapper = Mockito.mock(BizAiModelProfileMapper.class);
        BizAiUsageLogMapper usageLogMapper = Mockito.mock(BizAiUsageLogMapper.class);
        ISysConfigService sysConfigService = Mockito.mock(ISysConfigService.class);
        AiConfigService aiConfigService = Mockito.mock(AiConfigService.class);
        OpenAiCompatibleClient llmClient = Mockito.mock(OpenAiCompatibleClient.class);

        BizAiModelProfile p = buildProfile(10L, "DeepSeek-V3", "https://api.deepseek.com/v1", "sk-1", "deepseek-chat", 1, 1);
        p.setInputPricePer1m(new BigDecimal("2.0"));
        p.setOutputPricePer1m(new BigDecimal("8.0"));

        BizAiUsageLog log1 = new BizAiUsageLog();
        log1.setProfileId(10L);
        log1.setModelName("deepseek-chat");
        log1.setScene("MULTI_AGENT");
        log1.setPromptTokens(500000);
        log1.setCompletionTokens(250000);
        log1.setTotalTokens(750000);
        log1.setLatencyMs(1200);
        log1.setSuccess(1);
        log1.setFallbackUsed(1);
        log1.setCreateTime(LocalDateTime.now());

        when(profileMapper.selectList(any())).thenReturn(Arrays.asList(p));
        when(usageLogMapper.selectList(any())).thenReturn(Arrays.asList(log1));

        AiModelGatewayServiceImpl gateway = new AiModelGatewayServiceImpl(
                profileMapper, usageLogMapper, sysConfigService, aiConfigService, llmClient,
                Mockito.mock(SecurityUtils.class), new ObjectMapper());

        AiModelAnalyticsVO vo = gateway.getAnalytics(7);
        assertEquals(1L, vo.getTotalRequests());
        assertEquals(750000L, vo.getTotalTokens());
        assertEquals(1L, vo.getFallbackCount());
        // 0.5M * 2.0 + 0.25M * 8.0 = 1.0 + 2.0 = 3.0
        assertEquals(3.0, vo.getEstimatedCost(), 0.01);
        assertEquals(1, vo.getByModel().size());
        assertEquals(1, vo.getByScene().size());
    }

    @Test
    void shouldInjectL2SummaryAndCollectOverflowWithWatermark() {
        TutorContextBuilder builder = new TutorContextBuilder();
        List<BizAiTutorMessage> history = new ArrayList<BizAiTutorMessage>();
        for (int i = 1; i <= 12; i++) {
            BizAiTutorMessage m = new BizAiTutorMessage();
            m.setMessageId((long) i);
            m.setRole(i % 2 == 1 ? "user" : "assistant");
            m.setContent("消息内容 #" + i);
            history.add(m);
        }

        // Keep recent 4 turns (8 messages) => overflow should be IDs 1..4; with watermark=2 => only IDs 3..4
        List<BizAiTutorMessage> overflow = builder.collectOverflowMessages(history, 2L, 4);
        assertEquals(2, overflow.size());
        assertEquals(Long.valueOf(3L), overflow.get(0).getMessageId());
        assertEquals(Long.valueOf(4L), overflow.get(1).getMessageId());

        LlmRuntimeConfig cfg = LlmRuntimeConfig.builder().model("deepseek-chat").maxTokens(2048).build();
        LlmChatRequest req = builder.buildRequest(
                cfg, "基础系统提示", "学习者已掌握快速排序思路，对稳定性仍存疑惑。", history, "归并排序呢？", 4, 0.5, Boolean.TRUE);
        assertEquals(Boolean.TRUE, req.getStream());
        assertEquals(Double.valueOf(0.5), req.getTemperature());
        assertTrue(req.getMessages().get(0).getContent().contains("此前多轮对话滚动记忆摘要"));
        // 1 system + max (4*2 - 1 = 7) recent turns
        assertTrue(req.getMessages().size() <= 8);
        assertEquals("user", req.getMessages().get(1).getRole());
    }

    @Test
    void shouldMapMultiAiPerspectiveCorrectlyForEachSpeaker() {
        BizAiDiscussionSession session = new BizAiDiscussionSession();
        session.setTitle("银行家算法 vs 两阶段锁");
        session.setTopic("对比操作系统死锁避免与数据库事务锁协议");
        session.setMaxRounds(3);

        DiscussionParticipantDTO teacher = new DiscussionParticipantDTO();
        teacher.setName("命题老师");
        teacher.setRoleKey("TEACHER");
        teacher.setPersonaPrompt("聚焦考点和底层区别");

        DiscussionParticipantDTO challenger = new DiscussionParticipantDTO();
        challenger.setName("审题学霸");
        challenger.setRoleKey("CHALLENGER");
        challenger.setPersonaPrompt("提出反例与追问");

        List<DiscussionParticipantDTO> seats = Arrays.asList(teacher, challenger);

        BizAiDiscussionMessage m1 = new BizAiDiscussionMessage();
        m1.setRoundNo(1);
        m1.setSpeakerType("AGENT");
        m1.setSpeakerName("命题老师");
        m1.setSpeakerRole("TEACHER");
        m1.setModelName("deepseek-chat");
        m1.setContent("银行家算法属于死锁避免，依赖最大需求声明。");

        BizAiDiscussionMessage m2 = new BizAiDiscussionMessage();
        m2.setRoundNo(1);
        m2.setSpeakerType("AGENT");
        m2.setSpeakerName("审题学霸");
        m2.setSpeakerRole("CHALLENGER");
        m2.setModelName("qwen-plus");
        m2.setContent("如果事务无法预知锁需求，2PL 是否仍可能死锁？");

        BizAiDiscussionMessage m3 = new BizAiDiscussionMessage();
        m3.setRoundNo(2);
        m3.setSpeakerType("USER");
        m3.setSpeakerName("学习者");
        m3.setContent("请顺便讲一下严格两阶段锁 S2PL！");

        List<LlmChatRequest.Message> teacherView = DiscussionPromptSupport.buildSpeakerMessages(
                session, seats, teacher, Arrays.asList(m1, m2, m3), "", 2);

        // system + topic(user) + m1(assistant) + m2(user) + m3(user)
        assertEquals(5, teacherView.size());
        assertEquals("system", teacherView.get(0).getRole());
        assertEquals("assistant", teacherView.get(2).getRole());
        assertEquals("user", teacherView.get(3).getRole());
        assertTrue(teacherView.get(3).getContent().contains("审题学霸"));
        assertTrue(teacherView.get(3).getContent().contains("qwen-plus"));
        assertEquals("user", teacherView.get(4).getRole());
        assertTrue(teacherView.get(4).getContent().contains("学习者插话"));

        // Verify tail is never assistant even if speaker just spoke last
        List<LlmChatRequest.Message> sameSpeakerTail = DiscussionPromptSupport.buildSpeakerMessages(
                session, seats, teacher, Arrays.asList(m1), "", 2);
        assertFalse("assistant".equals(sameSpeakerTail.get(sameSpeakerTail.size() - 1).getRole()));
    }

    @Test
    void shouldMapEntitiesWithMapStructConvertersSafely() {
        BizAiModelProfile profile = buildProfile(9L, "DeepSeek-V3", "https://api.deepseek.com/v1", "sk-secret123456", "deepseek-chat", 1, 1);
        AiModelProfileVO adminVo = AiModelProfileConverter.INSTANCE.toAdminVO(profile);
        assertEquals("https://api.deepseek.com/v1", adminVo.getBaseUrl());
        assertTrue(adminVo.isApiKeyConfigured());
        assertTrue(adminVo.getApiKeyMasked().contains("****"));
        assertTrue(adminVo.isDefault());

        AiModelProfileVO learnerVo = AiModelProfileConverter.INSTANCE.toLearnerVO(profile);
        assertEquals("DeepSeek-V3", learnerVo.getProfileName());
        assertNull(learnerVo.getBaseUrl());
        assertNull(learnerVo.getApiKeyMasked());
        assertFalse(learnerVo.isApiKeyConfigured());

        BizAiDiscussionSession disc = new BizAiDiscussionSession();
        disc.setDiscussionId(77L);
        disc.setTitle("圆桌测试");
        disc.setTotalTokens(null);
        DiscussionSessionVO discVo = AiDiscussionConverter.INSTANCE.toSessionVO(disc, new ArrayList<DiscussionParticipantDTO>());
        assertEquals(Long.valueOf(77L), discVo.getDiscussionId());
        assertEquals(Integer.valueOf(0), discVo.getTotalTokens());

        BizAiDiscussionMessage msg = new BizAiDiscussionMessage();
        msg.setMessageId(88L);
        msg.setSpeakerName("命题老师");
        msg.setTokenUsed(null);
        msg.setLatencyMs(null);
        DiscussionMessageVO msgVo = AiDiscussionConverter.INSTANCE.toMessageVO(msg);
        assertEquals(Integer.valueOf(0), msgVo.getTokenUsed());
        assertEquals(Integer.valueOf(0), msgVo.getLatencyMs());

        BizAiTutorSession tutor = new BizAiTutorSession();
        tutor.setSessionId(66L);
        tutor.setTitle("私教会话");
        tutor.setMessageCount(null);
        TutorSessionVO tutorVo = AiTutorConverter.INSTANCE.toSessionVO(tutor);
        assertEquals(Integer.valueOf(0), tutorVo.getMessageCount());
    }

    private BizAiModelProfile buildProfile(Long id, String name, String baseUrl, String key,
                                           String model, int priority, int isDefault) {
        BizAiModelProfile p = new BizAiModelProfile();
        p.setProfileId(id);
        p.setProfileName(name);
        p.setProviderCode("OPENAI");
        p.setProtocol("OPENAI_COMPATIBLE");
        p.setBaseUrl(baseUrl);
        p.setApiKey(key);
        p.setModelName(model);
        p.setTemperature(new BigDecimal("0.70"));
        p.setMaxTokens(2048);
        p.setTimeoutSeconds(60);
        p.setContextWindow(32768);
        p.setSupportsStream(1);
        p.setAllowLearnerSelect(1);
        p.setIsDefault(isDefault);
        p.setPriority(priority);
        p.setEnabled(1);
        return p;
    }
}
