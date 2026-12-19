package com.card.learn.module.learning.exam;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.card.learn.common.constant.ExamAttemptStatus;
import com.card.learn.common.constant.QuestionType;
import com.card.learn.common.exception.BusinessException;
import com.card.learn.module.learning.mapper.BizExamAnswerMapper;
import com.card.learn.module.learning.mapper.BizExamAttemptMapper;
import com.card.learn.module.learning.mapper.BizExamQuestionMapper;
import com.card.learn.module.learning.model.entity.BizExamAnswer;
import com.card.learn.module.learning.model.entity.BizExamAttempt;
import com.card.learn.module.learning.model.entity.BizExamQuestion;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 模考简答题自动批改与总分重算组件（v2.2）
 */
@Component
@RequiredArgsConstructor
public class ExamEssayGrader {

    private final BizExamAttemptMapper attemptMapper;
    private final BizExamQuestionMapper questionMapper;
    private final BizExamAnswerMapper answerMapper;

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

        int gradedCount = 0;
        BigDecimal totalObtained = BigDecimal.ZERO;
        int correct = 0;
        int wrong = 0;

        for (BizExamQuestion q : questions) {
            BizExamAnswer ans = answerMap.get(q.getQuestionId());
            if (QuestionType.fromCode(q.getQuestionType()) == QuestionType.ESSAY && ans != null) {
                EssayGradeParser.GradeResult gr = EssayGradeParser.gradeByKeywordOverlap(
                        ans.getUserAnswer(), q.getAnswer(), q.getScore());
                ans.setIsCorrect(gr.getIsCorrect());
                ans.setScoreAwarded(gr.getScoreAwarded());
                ans.setAiFeedback(gr.getFeedback());
                answerMapper.updateById(ans);
                gradedCount++;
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
        resp.put("obtainedScore", totalObtained);
        resp.put("correctCount", correct);
        resp.put("wrongCount", wrong);
        return resp;
    }
}
