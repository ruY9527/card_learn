package com.card.learn.module.learning.exam;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.card.learn.common.constant.ExamAttemptStatus;
import com.card.learn.common.exception.BusinessException;
import com.card.learn.common.util.Preconditions;
import com.card.learn.module.learning.converter.ExamConverter;
import com.card.learn.module.learning.mapper.BizExamAnswerMapper;
import com.card.learn.module.learning.mapper.BizExamAttemptMapper;
import com.card.learn.module.learning.mapper.BizExamPaperMapper;
import com.card.learn.module.learning.mapper.BizExamQuestionMapper;
import com.card.learn.module.learning.model.entity.BizExamAnswer;
import com.card.learn.module.learning.model.entity.BizExamAttempt;
import com.card.learn.module.learning.model.entity.BizExamPaper;
import com.card.learn.module.learning.model.entity.BizExamQuestion;
import com.card.learn.module.learning.model.vo.ExamAttemptSummaryVO;
import com.card.learn.module.learning.model.vo.ExamQuestionVO;
import com.card.learn.module.learning.model.vo.ExamStartVO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 模考断点续考恢复支撑组件（v3.6）
 * <p>
 * 严格校验 attempt.userId == currentUserId 防 IDOR；
 * IN_PROGRESS 会话强制剥离 answer / analysis / isCorrect / scoreAwarded，仅回显 userAnswer 与 remainingSeconds；
 * 已交卷会话拒绝按进行中态恢复。
 */
@Component
@RequiredArgsConstructor
public class ExamAttemptResumeSupport {

    private final BizExamAttemptMapper attemptMapper;
    private final BizExamPaperMapper paperMapper;
    private final BizExamQuestionMapper questionMapper;
    private final BizExamAnswerMapper answerMapper;

    public BizExamAttempt requireOwnAttempt(Long userId, Long attemptId) {
        Preconditions.requireUser(userId);
        BizExamAttempt attempt = attemptMapper.selectById(attemptId);
        if (attempt == null || !userId.equals(attempt.getUserId())) {
            throw new BusinessException("模考记录不存在或无权访问");
        }
        return attempt;
    }

    public List<ExamAttemptSummaryVO> listInProgress(Long userId) {
        Preconditions.requireUser(userId);
        List<BizExamAttempt> attempts = attemptMapper.selectList(
                new LambdaQueryWrapper<BizExamAttempt>()
                        .eq(BizExamAttempt::getUserId, userId)
                        .eq(BizExamAttempt::getStatus, ExamAttemptStatus.IN_PROGRESS.getCode())
                        .orderByDesc(BizExamAttempt::getStartedAt));
        List<ExamAttemptSummaryVO> result = new ArrayList<ExamAttemptSummaryVO>(attempts.size());
        for (BizExamAttempt attempt : attempts) {
            BizExamPaper paper = attempt.getPaperId() == null ? null : paperMapper.selectById(attempt.getPaperId());
            result.add(ExamConverter.INSTANCE.toAttemptSummaryVO(attempt, paper == null ? "" : paper.getTitle()));
        }
        return result;
    }

    public ExamStartVO resumeAttempt(Long userId, Long attemptId, LocalDateTime now) {
        BizExamAttempt attempt = requireOwnAttempt(userId, attemptId);
        if (!ExamAttemptStatus.IN_PROGRESS.getCode().equals(attempt.getStatus())) {
            throw new BusinessException("该模考已交卷，请查看诊断报告");
        }
        BizExamPaper paper = attempt.getPaperId() == null ? null : paperMapper.selectById(attempt.getPaperId());
        ExamStartVO vo = toResumeHeader(attempt, paper, now);
        if (attempt.getPaperId() == null) {
            return vo;
        }
        List<BizExamQuestion> questions = questionMapper.selectList(
                new LambdaQueryWrapper<BizExamQuestion>()
                        .eq(BizExamQuestion::getPaperId, attempt.getPaperId())
                        .orderByAsc(BizExamQuestion::getQuestionNo));
        Map<Long, BizExamAnswer> answerMap = new HashMap<Long, BizExamAnswer>();
        List<BizExamAnswer> answers = answerMapper.selectList(
                new LambdaQueryWrapper<BizExamAnswer>().eq(BizExamAnswer::getAttemptId, attemptId));
        for (BizExamAnswer ans : answers) {
            answerMap.put(ans.getQuestionId(), ans);
        }
        for (BizExamQuestion q : questions) {
            vo.getQuestions().add(toSafeQuestionVO(q, answerMap.get(q.getQuestionId())));
        }
        return vo;
    }

    /** 组装续考会话头信息并计算实时剩余秒数 */
    public static ExamStartVO toResumeHeader(BizExamAttempt attempt, BizExamPaper paper, LocalDateTime now) {
        ExamStartVO vo = new ExamStartVO();
        vo.setAttemptId(attempt.getAttemptId());
        vo.setPaperId(attempt.getPaperId());
        vo.setTitle(paper == null ? "" : paper.getTitle());
        vo.setDurationMinutes(paper == null ? null : paper.getDurationMinutes());
        vo.setTotalScore(attempt.getTotalScore());
        vo.setStartedAt(attempt.getStartedAt());
        vo.setRemainingSeconds(computeRemainingSeconds(
                attempt.getStartedAt(), paper == null ? null : paper.getDurationMinutes(), now));
        return vo;
    }

    /** 剩余秒数：按 startedAt + durationMinutes 计算，最小钳位 0 */
    public static int computeRemainingSeconds(LocalDateTime startedAt, Integer durationMinutes, LocalDateTime now) {
        if (startedAt == null || durationMinutes == null || durationMinutes <= 0 || now == null) {
            return 0;
        }
        long totalSeconds = durationMinutes.longValue() * 60L;
        long elapsedSeconds = Duration.between(startedAt, now).getSeconds();
        long remaining = totalSeconds - elapsedSeconds;
        if (remaining <= 0L) {
            return 0;
        }
        return remaining > Integer.MAX_VALUE ? Integer.MAX_VALUE : (int) remaining;
    }

    /** 进行中题目录出：答案、解析、判分结果一律不填充，防止作弊泄露 */
    public static ExamQuestionVO toSafeQuestionVO(BizExamQuestion q, BizExamAnswer ans) {
        return ExamConverter.INSTANCE.toSafeQuestionVO(q, ans);
    }
}
