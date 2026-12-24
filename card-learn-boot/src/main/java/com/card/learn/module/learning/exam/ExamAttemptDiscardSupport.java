package com.card.learn.module.learning.exam;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.card.learn.common.constant.ExamAttemptStatus;
import com.card.learn.common.exception.BusinessException;
import com.card.learn.module.learning.mapper.BizExamAnswerMapper;
import com.card.learn.module.learning.mapper.BizExamAttemptMapper;
import com.card.learn.module.learning.model.entity.BizExamAnswer;
import com.card.learn.module.learning.model.entity.BizExamAttempt;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * 模考会话放弃/删除支撑组件（v3.7）
 * <p>
 * 严格校验 attempt.userId == currentUserId 防 IDOR；
 * 仅允许删除 IN_PROGRESS 会话，已交卷 SUBMITTED 历史成绩禁止删除；
 * 单事务内先删 biz_exam_answer 明细，再删 biz_exam_attempt 主记录，避免孤儿数据。
 */
@Component
@RequiredArgsConstructor
public class ExamAttemptDiscardSupport {

    private final BizExamAttemptMapper attemptMapper;
    private final BizExamAnswerMapper answerMapper;
    private final ExamAttemptResumeSupport resumeSupport;

    public void discardAttempt(Long userId, Long attemptId) {
        BizExamAttempt attempt = resumeSupport.requireOwnAttempt(userId, attemptId);
        if (!ExamAttemptStatus.IN_PROGRESS.getCode().equals(attempt.getStatus())) {
            throw new BusinessException("该模考已交卷，不能放弃删除");
        }
        answerMapper.delete(
                new LambdaQueryWrapper<BizExamAnswer>().eq(BizExamAnswer::getAttemptId, attemptId));
        attemptMapper.deleteById(attemptId);
    }
}
