package com.card.learn.module.learning;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.card.learn.common.constant.ExamAttemptStatus;
import com.card.learn.common.exception.BusinessException;
import com.card.learn.module.learning.exam.ExamAttemptDiscardSupport;
import com.card.learn.module.learning.exam.ExamAttemptResumeSupport;
import com.card.learn.module.learning.mapper.BizExamAnswerMapper;
import com.card.learn.module.learning.mapper.BizExamAttemptMapper;
import com.card.learn.module.learning.mapper.BizExamPaperMapper;
import com.card.learn.module.learning.mapper.BizExamQuestionMapper;
import com.card.learn.module.learning.model.entity.BizExamAnswer;
import com.card.learn.module.learning.model.entity.BizExamAttempt;
import com.card.learn.module.learning.model.entity.BizExamPaper;
import com.card.learn.module.learning.model.entity.BizExamQuestion;
import com.card.learn.module.learning.model.vo.ExamAttemptSummaryVO;
import com.card.learn.module.learning.model.vo.ExamStartVO;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * v3.6 + v3.7 模考断点续考与放弃单测：本人恢复且答案解析严格剥离、userAnswer 回显、
 * remainingSeconds 钳位 ≥ 0、越权 BusinessException、已交卷拒绝按进行中恢复；
 * 本人放弃 IN_PROGRESS 先删答案明细再删主记录、拒绝删除已交卷记录、越权删除抛 BusinessException。
 */
@ExtendWith(MockitoExtension.class)
class ExamResumeTest {

    @Mock private BizExamAttemptMapper attemptMapper;
    @Mock private BizExamPaperMapper paperMapper;
    @Mock private BizExamQuestionMapper questionMapper;
    @Mock private BizExamAnswerMapper answerMapper;

    private ExamAttemptResumeSupport support() {
        return new ExamAttemptResumeSupport(attemptMapper, paperMapper, questionMapper, answerMapper);
    }

    private ExamAttemptDiscardSupport discardSupport() {
        return new ExamAttemptDiscardSupport(attemptMapper, answerMapper, support());
    }

    private BizExamAttempt attempt(long attemptId, long userId, String status, LocalDateTime startedAt) {
        BizExamAttempt a = new BizExamAttempt();
        a.setAttemptId(attemptId);
        a.setPaperId(100L);
        a.setUserId(userId);
        a.setStatus(status);
        a.setStartedAt(startedAt);
        a.setTotalScore(new BigDecimal("100.00"));
        return a;
    }

    private BizExamPaper paper() {
        BizExamPaper p = new BizExamPaper();
        p.setPaperId(100L);
        p.setTitle("2025 计算机统考真题");
        p.setDurationMinutes(120);
        return p;
    }

    private BizExamQuestion question() {
        BizExamQuestion q = new BizExamQuestion();
        q.setQuestionId(1L);
        q.setPaperId(100L);
        q.setQuestionNo(1);
        q.setQuestionType("SINGLE");
        q.setStem("进程与线程的区别是什么？");
        q.setAnswer("SECRET_ANSWER");
        q.setAnalysis("SECRET_ANALYSIS");
        return q;
    }

    @Test
    void resumesOwnInProgressAttemptWithStrictAnswerStripping() throws Exception {
        LocalDateTime now = LocalDateTime.of(2026, 12, 24, 12, 0);
        when(attemptMapper.selectById(10L))
                .thenReturn(attempt(10L, 7L, ExamAttemptStatus.IN_PROGRESS.getCode(), now.minusMinutes(10)));
        when(paperMapper.selectById(100L)).thenReturn(paper());
        when(questionMapper.selectList(any())).thenReturn(Collections.singletonList(question()));
        BizExamAnswer ans = new BizExamAnswer();
        ans.setAttemptId(10L);
        ans.setQuestionId(1L);
        ans.setUserAnswer("B");
        when(answerMapper.selectList(any())).thenReturn(Collections.singletonList(ans));

        ExamStartVO vo = support().resumeAttempt(7L, 10L, now);
        assertNotNull(vo);
        assertEquals(10L, vo.getAttemptId());
        assertEquals("2025 计算机统考真题", vo.getTitle());
        assertEquals(6600, vo.getRemainingSeconds());
        assertEquals(1, vo.getQuestions().size());
        assertEquals("B", vo.getQuestions().get(0).getUserAnswer());
        assertNull(vo.getQuestions().get(0).getAnswer());
        assertNull(vo.getQuestions().get(0).getAnalysis());
        assertNull(vo.getQuestions().get(0).getIsCorrect());
        assertNull(vo.getQuestions().get(0).getScoreAwarded());

        ObjectMapper mapper = new ObjectMapper();
        mapper.registerModule(new JavaTimeModule());
        String json = mapper.writeValueAsString(vo);
        assertFalse(json.contains("SECRET_ANSWER"), "进行中态严禁泄露标准答案");
        assertFalse(json.contains("SECRET_ANALYSIS"), "进行中态严禁泄露解析");
    }

    @Test
    void remainingSecondsClampedAtZeroWhenExamExpired() {
        LocalDateTime now = LocalDateTime.of(2026, 12, 24, 12, 0);
        when(attemptMapper.selectById(11L))
                .thenReturn(attempt(11L, 7L, ExamAttemptStatus.IN_PROGRESS.getCode(), now.minusMinutes(200)));
        when(paperMapper.selectById(100L)).thenReturn(paper());
        when(questionMapper.selectList(any())).thenReturn(Collections.emptyList());
        when(answerMapper.selectList(any())).thenReturn(Collections.emptyList());

        ExamStartVO vo = support().resumeAttempt(7L, 11L, now);
        assertEquals(0, vo.getRemainingSeconds());
        assertEquals(0, ExamAttemptResumeSupport.computeRemainingSeconds(null, 120, now));
    }

    @Test
    void rejectsForeignAttemptWithBusinessException() {
        when(attemptMapper.selectById(12L))
                .thenReturn(attempt(12L, 99L, ExamAttemptStatus.IN_PROGRESS.getCode(), LocalDateTime.now()));
        assertThrows(BusinessException.class, () -> support().resumeAttempt(7L, 12L, LocalDateTime.now()));
        assertThrows(BusinessException.class, () -> support().requireOwnAttempt(null, 12L));
    }

    @Test
    void rejectsSubmittedAttemptAsInProgressResume() {
        when(attemptMapper.selectById(13L))
                .thenReturn(attempt(13L, 7L, ExamAttemptStatus.SUBMITTED.getCode(), LocalDateTime.now()));
        assertThrows(BusinessException.class,
                () -> support().resumeAttempt(7L, 13L, LocalDateTime.now()));
    }

    @Test
    void listsOnlyOwnInProgressAttempts() {
        when(attemptMapper.selectList(any())).thenReturn(Collections.singletonList(
                attempt(14L, 7L, ExamAttemptStatus.IN_PROGRESS.getCode(), LocalDateTime.now())));
        when(paperMapper.selectById(100L)).thenReturn(paper());

        List<ExamAttemptSummaryVO> list = support().listInProgress(7L);
        assertEquals(1, list.size());
        assertEquals(14L, list.get(0).getAttemptId());
        assertEquals("2025 计算机统考真题", list.get(0).getPaperTitle());
        assertEquals(ExamAttemptStatus.IN_PROGRESS.getCode(), list.get(0).getStatus());
    }

    @Test
    void discardsOwnInProgressAttemptAndDeletesAnswersFirst() {
        when(attemptMapper.selectById(20L))
                .thenReturn(attempt(20L, 7L, ExamAttemptStatus.IN_PROGRESS.getCode(), LocalDateTime.now()));

        discardSupport().discardAttempt(7L, 20L);

        InOrder order = inOrder(answerMapper, attemptMapper);
        order.verify(answerMapper).delete(any(LambdaQueryWrapper.class));
        order.verify(attemptMapper).deleteById(20L);
    }

    @Test
    void rejectsDiscardOfSubmittedAttempt() {
        when(attemptMapper.selectById(21L))
                .thenReturn(attempt(21L, 7L, ExamAttemptStatus.SUBMITTED.getCode(), LocalDateTime.now()));

        assertThrows(BusinessException.class, () -> discardSupport().discardAttempt(7L, 21L));
        verify(answerMapper, never()).delete(any());
        verify(attemptMapper, never()).deleteById(any());
    }

    @Test
    void rejectsDiscardOfForeignAttempt() {
        when(attemptMapper.selectById(22L))
                .thenReturn(attempt(22L, 99L, ExamAttemptStatus.IN_PROGRESS.getCode(), LocalDateTime.now()));

        assertThrows(BusinessException.class, () -> discardSupport().discardAttempt(7L, 22L));
        verify(answerMapper, never()).delete(any());
        verify(attemptMapper, never()).deleteById(any());
    }
}
