package com.card.learn.module.learning;

import com.card.learn.common.constant.ExamAttemptStatus;
import com.card.learn.infrastructure.ai.LlmRuntimeConfig;
import com.card.learn.infrastructure.ai.OpenAiCompatibleClient;
import com.card.learn.module.ai.service.AiConfigService;
import com.card.learn.module.ai.service.AiQuotaService;
import com.card.learn.module.learning.exam.ExamEssayGrader;
import com.card.learn.module.learning.mapper.BizExamAnswerMapper;
import com.card.learn.module.learning.mapper.BizExamAttemptMapper;
import com.card.learn.module.learning.mapper.BizExamQuestionMapper;
import com.card.learn.module.learning.model.entity.BizExamAnswer;
import com.card.learn.module.learning.model.entity.BizExamAttempt;
import com.card.learn.module.learning.model.entity.BizExamQuestion;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.Collections;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * v2.8 ExamEssayGrader 单测：LLM 正常批改、分数钳位、异常/未启用/超配额降级
 */
@ExtendWith(MockitoExtension.class)
class ExamEssayGraderTest {

    @Mock private BizExamAttemptMapper attemptMapper;
    @Mock private BizExamQuestionMapper questionMapper;
    @Mock private BizExamAnswerMapper answerMapper;
    @Mock private AiConfigService aiConfigService;
    @Mock private AiQuotaService aiQuotaService;
    @Mock private OpenAiCompatibleClient llmClient;

    private ExamEssayGrader grader;

    @BeforeEach
    void setUp() {
        grader = new ExamEssayGrader(attemptMapper, questionMapper, answerMapper,
                aiConfigService, aiQuotaService, llmClient);
    }

    private void mockAttemptAndQuestion() {
        BizExamAttempt attempt = new BizExamAttempt();
        attempt.setAttemptId(100L);
        attempt.setUserId(7L);
        attempt.setPaperId(9L);
        attempt.setStatus(ExamAttemptStatus.SUBMITTED.getCode());
        when(attemptMapper.selectById(100L)).thenReturn(attempt);

        BizExamQuestion q = new BizExamQuestion();
        q.setQuestionId(10L);
        q.setPaperId(9L);
        q.setQuestionType("ESSAY");
        q.setStem("简述 TCP 三次握手");
        q.setAnswer("SYN, SYN-ACK, ACK 同步序列号并确认双方收发能力");
        q.setScore(new BigDecimal("10.00"));
        when(questionMapper.selectList(any())).thenReturn(Collections.singletonList(q));

        BizExamAnswer ans = new BizExamAnswer();
        ans.setAnswerId(11L);
        ans.setAttemptId(100L);
        ans.setQuestionId(10L);
        ans.setUserAnswer("SYN SYN-ACK ACK 同步序列号并确认双方收发能力");
        when(answerMapper.selectList(any())).thenReturn(Collections.singletonList(ans));
    }

    private LlmRuntimeConfig configured() {
        return LlmRuntimeConfig.builder()
                .enabled(true).baseUrl("https://api.example.com/v1").apiKey("sk-test")
                .model("gpt-4o-mini").timeoutSeconds(5).maxTokens(768).build();
    }

    @Test
    void llmNormalReturnClampsScoreAndMarksLlmMode() {
        mockAttemptAndQuestion();
        when(aiConfigService.getRuntimeConfig()).thenReturn(configured());
        when(aiQuotaService.tryConsume(7L)).thenReturn(true);
        when(llmClient.chatContent(any(), any())).thenReturn("{\"score\": 99, \"feedback\": \"采分点完整\"}");

        Map<String, Object> resp = grader.gradeAttemptEssays(7L, 100L);
        assertEquals("LLM", resp.get("gradeMode"));
        assertEquals(1, resp.get("llmGradedCount"));
        assertEquals(new BigDecimal("10.00"), resp.get("obtainedScore"));

        ArgumentCaptor<BizExamAnswer> captor = ArgumentCaptor.forClass(BizExamAnswer.class);
        verify(answerMapper).updateById(captor.capture());
        assertEquals("采分点完整", captor.getValue().getAiFeedback());
    }

    @Test
    void llmExceptionRefundsQuotaAndFallsBackToLexical() {
        mockAttemptAndQuestion();
        when(aiConfigService.getRuntimeConfig()).thenReturn(configured());
        when(aiQuotaService.tryConsume(7L)).thenReturn(true);
        when(llmClient.chatContent(any(), any())).thenThrow(new IllegalStateException("timeout"));

        Map<String, Object> resp = grader.gradeAttemptEssays(7L, 100L);
        assertEquals("LEXICAL_FALLBACK", resp.get("gradeMode"));
        assertEquals(0, resp.get("llmGradedCount"));
        verify(aiQuotaService).refund(7L);
    }

    @Test
    void aiDisabledFallsBackWithoutConsumingQuota() {
        mockAttemptAndQuestion();
        LlmRuntimeConfig disabled = new LlmRuntimeConfig();
        disabled.setEnabled(false);
        when(aiConfigService.getRuntimeConfig()).thenReturn(disabled);

        Map<String, Object> resp = grader.gradeAttemptEssays(7L, 100L);
        assertEquals("LEXICAL_FALLBACK", resp.get("gradeMode"));
        verify(aiQuotaService, never()).tryConsume(anyLong());
        verify(llmClient, never()).chatContent(any(), any());
    }

    @Test
    void quotaExhaustedFallsBack() {
        mockAttemptAndQuestion();
        when(aiConfigService.getRuntimeConfig()).thenReturn(configured());
        when(aiQuotaService.tryConsume(7L)).thenReturn(false);

        Map<String, Object> resp = grader.gradeAttemptEssays(7L, 100L);
        assertEquals("LEXICAL_FALLBACK", resp.get("gradeMode"));
        verify(llmClient, never()).chatContent(any(), any());
    }

    @Test
    void malformedLlmJsonFallsBackWithClampedScore() {
        mockAttemptAndQuestion();
        when(aiConfigService.getRuntimeConfig()).thenReturn(configured());
        when(aiQuotaService.tryConsume(7L)).thenReturn(true);
        when(llmClient.chatContent(any(), any())).thenReturn("sorry cannot grade");

        Map<String, Object> resp = grader.gradeAttemptEssays(7L, 100L);
        assertEquals("LEXICAL_FALLBACK", resp.get("gradeMode"));
        BigDecimal score = (BigDecimal) resp.get("obtainedScore");
        assertEquals(true, score.compareTo(BigDecimal.ZERO) >= 0);
        assertEquals(true, score.compareTo(new BigDecimal("10.00")) <= 0);
    }
}
