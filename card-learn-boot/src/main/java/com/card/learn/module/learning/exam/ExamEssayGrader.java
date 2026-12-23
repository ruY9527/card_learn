package com.card.learn.module.learning.exam;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.card.learn.common.constant.ExamAttemptStatus;
import com.card.learn.common.constant.QuestionType;
import com.card.learn.common.exception.BusinessException;
import com.card.learn.infrastructure.ai.LlmChatRequest;
import com.card.learn.infrastructure.ai.LlmRuntimeConfig;
import com.card.learn.infrastructure.ai.OpenAiCompatibleClient;
import com.card.learn.module.ai.service.AiConfigService;
import com.card.learn.module.ai.service.AiQuotaService;
import com.card.learn.module.ai.support.AiPromptTemplates;
import com.card.learn.module.learning.mapper.BizExamAnswerMapper;
import com.card.learn.module.learning.mapper.BizExamAttemptMapper;
import com.card.learn.module.learning.mapper.BizExamQuestionMapper;
import com.card.learn.module.learning.model.entity.BizExamAnswer;
import com.card.learn.module.learning.model.entity.BizExamAttempt;
import com.card.learn.module.learning.model.entity.BizExamQuestion;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 模考简答题自动批改与总分重算组件（v2.2 离线评分，v2.8 接入 LLM 智能批改 + 无缝降级）
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ExamEssayGrader {

    private static final String GRADE_MODE_LLM = "LLM";
    private static final String GRADE_MODE_FALLBACK = "LEXICAL_FALLBACK";
    private static final int ESSAY_MAX_TOKENS = 768;

    private final BizExamAttemptMapper attemptMapper;
    private final BizExamQuestionMapper questionMapper;
    private final BizExamAnswerMapper answerMapper;
    private final AiConfigService aiConfigService;
    private final AiQuotaService aiQuotaService;
    private final OpenAiCompatibleClient llmClient;

    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> gradeAttemptEssays(Long userId, Long attemptId) {
        if (userId == null) {
            throw new BusinessException("请先登录");
        }
        BizExamAttempt attempt = attemptMapper.selectById(attemptId);
        if (attempt == null || !userId.equals(attempt.getUserId())) {
            throw new BusinessException("模考记录不存在或无权访问");
        }
        if (!ExamAttemptStatus.SUBMITTED.getCode().equals(attempt.getStatus())) {
            throw new BusinessException("请先交卷再进行简答题批改");
        }
        List<BizExamQuestion> questions = questionMapper.selectList(
                new LambdaQueryWrapper<BizExamQuestion>().eq(BizExamQuestion::getPaperId, attempt.getPaperId()));
        List<BizExamAnswer> answers = answerMapper.selectList(
                new LambdaQueryWrapper<BizExamAnswer>().eq(BizExamAnswer::getAttemptId, attemptId));
        Map<Long, BizExamAnswer> answerMap = new HashMap<Long, BizExamAnswer>();
        for (BizExamAnswer a : answers) {
            answerMap.put(a.getQuestionId(), a);
        }

        LlmRuntimeConfig config = aiConfigService.getRuntimeConfig();
        int gradedCount = 0;
        int llmGradedCount = 0;
        BigDecimal totalObtained = BigDecimal.ZERO;
        int correct = 0;
        int wrong = 0;

        for (BizExamQuestion q : questions) {
            BizExamAnswer ans = answerMap.get(q.getQuestionId());
            if (QuestionType.fromCode(q.getQuestionType()) == QuestionType.ESSAY && ans != null) {
                EssayGradeParser.GradeResult gr = gradeEssay(userId, config, q, ans);
                ans.setIsCorrect(gr.getIsCorrect());
                ans.setScoreAwarded(gr.getScoreAwarded());
                ans.setAiFeedback(gr.getFeedback());
                answerMapper.updateById(ans);
                gradedCount++;
                if (GRADE_MODE_LLM.equals(gr.getGradeMode())) {
                    llmGradedCount++;
                }
            }
            if (ans != null) {
                if (ans.getScoreAwarded() != null) {
                    totalObtained = totalObtained.add(ans.getScoreAwarded());
                }
                if (Integer.valueOf(1).equals(ans.getIsCorrect())) {
                    correct++;
                } else if (Integer.valueOf(0).equals(ans.getIsCorrect())) {
                    wrong++;
                }
            }
        }

        attempt.setObtainedScore(totalObtained);
        attempt.setCorrectCount(correct);
        attempt.setWrongCount(wrong);
        attemptMapper.updateById(attempt);

        Map<String, Object> resp = new HashMap<String, Object>();
        resp.put("attemptId", attemptId);
        resp.put("gradedEssayCount", gradedCount);
        resp.put("llmGradedCount", llmGradedCount);
        resp.put("gradeMode", llmGradedCount > 0 ? GRADE_MODE_LLM : GRADE_MODE_FALLBACK);
        resp.put("obtainedScore", totalObtained);
        resp.put("correctCount", correct);
        resp.put("wrongCount", wrong);
        return resp;
    }

    /**
     * 单道简答题批改：AI 已配置且配额充足时调用 LLM，否则或失败自动降级至离线关键词评分
     */
    private EssayGradeParser.GradeResult gradeEssay(Long userId, LlmRuntimeConfig config,
                                                    BizExamQuestion question, BizExamAnswer answer) {
        if (config != null && config.isConfigured() && aiQuotaService.tryConsume(userId)) {
            try {
                String raw = llmClient.chatContent(config, LlmChatRequest.of(
                        config.getModel(),
                        AiPromptTemplates.ESSAY_GRADE_SYSTEM_PROMPT,
                        AiPromptTemplates.essayGradeUserPrompt(
                                question.getStem(), question.getAnswer(),
                                answer.getUserAnswer(), question.getScore()),
                        ESSAY_MAX_TOKENS));
                return EssayGradeParser.parseOrFallback(
                        raw, answer.getUserAnswer(), question.getAnswer(), question.getScore());
            } catch (RuntimeException e) {
                aiQuotaService.refund(userId);
                log.warn("LLM 简答批改失败，已降级至离线评分: {}", e.getMessage());
            }
        }
        return EssayGradeParser.gradeByKeywordOverlap(
                answer.getUserAnswer(), question.getAnswer(), question.getScore());
    }
}
