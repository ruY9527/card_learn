package com.card.learn.module.learning;

import com.card.learn.common.constant.QuizMode;
import com.card.learn.common.exception.BusinessException;
import com.card.learn.module.content.model.entity.BizCard;
import com.card.learn.module.learning.mapper.BizQuizItemMapper;
import com.card.learn.module.learning.mapper.BizQuizSessionMapper;
import com.card.learn.module.learning.model.dto.SimpleReviewDTO;
import com.card.learn.module.learning.model.entity.BizQuizSession;
import com.card.learn.module.learning.model.vo.QuizReportVO;
import com.card.learn.module.learning.quiz.QuizCandidateLoader;
import com.card.learn.module.learning.quiz.QuizCandidatePool;
import com.card.learn.module.learning.quiz.ReportRow;
import com.card.learn.module.learning.quiz.SprintQuizGenerator;
import com.card.learn.module.learning.service.ILearningService;
import com.card.learn.module.learning.service.impl.QuizServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 冲刺组卷引擎单元测试：四种策略、不足降级、分数/诊断报告、SM-2 回流。
 */
@ExtendWith(MockitoExtension.class)
class SprintQuizGeneratorTest {

    @Mock
    private BizQuizSessionMapper sessionMapper;

    @Mock
    private BizQuizItemMapper itemMapper;

    @Mock
    private QuizCandidateLoader candidateLoader;

    @Mock
    private ILearningService learningService;

    private QuizServiceImpl quizService;

    @BeforeEach
    void setUp() {
        quizService = new QuizServiceImpl(sessionMapper, itemMapper, candidateLoader, learningService);
    }

    private BizCard card(long id, long subjectId) {
        BizCard card = new BizCard();
        card.setCardId(id);
        card.setSubjectId(subjectId);
        card.setCardType("QA");
        return card;
    }

    private QuizCandidatePool pool() {
        QuizCandidatePool pool = new QuizCandidatePool();
        pool.setWeakCards(new ArrayList<BizCard>(Arrays.asList(
                card(1L, 1L), card(2L, 1L), card(3L, 1L), card(4L, 1L),
                card(5L, 1L), card(6L, 1L), card(7L, 1L))));
        pool.setLowProficiencyCards(new ArrayList<BizCard>(Arrays.asList(card(101L, 1L), card(102L, 1L))));
        pool.setChapterCards(new ArrayList<BizCard>(Arrays.asList(card(6L, 1L), card(7L, 1L))));
        pool.setDeckCards(new ArrayList<BizCard>(Arrays.asList(card(8L, 1L), card(9L, 1L))));
        pool.setRandomCards(new ArrayList<BizCard>(Arrays.asList(card(10L, 1L), card(11L, 1L), card(12L, 1L))));
        return pool;
    }

    private ReportRow row(long cardId, int status, int seconds, long subjectId, long chapterId) {
        ReportRow row = new ReportRow();
        row.setCardId(cardId);
        row.setResultStatus(status);
        row.setTimeSpentSec(seconds);
        row.setSubjectId(subjectId);
        row.setSubjectName("科目" + subjectId);
        row.setChapterId(chapterId);
        row.setChapterName("章节" + chapterId);
        row.setFrontContent("卡片" + cardId);
        return row;
    }

    @Test
    void weakFirst_takes70PercentWeakAndFillsFromLowProficiency() {
        List<BizCard> cards = SprintQuizGenerator.generate(pool(), QuizMode.WEAK_FIRST, 10);
        assertEquals(10, cards.size());
        assertEquals(1L, cards.get(0).getCardId().longValue());
        assertEquals(7L, cards.get(6).getCardId().longValue());
        assertEquals(101L, cards.get(7).getCardId().longValue());
    }

    @Test
    void chapterMode_usesOnlyChapterPool() {
        List<BizCard> cards = SprintQuizGenerator.generate(pool(), QuizMode.CHAPTER, 5);
        assertEquals(2, cards.size());
        assertEquals(6L, cards.get(0).getCardId().longValue());
        assertEquals(7L, cards.get(1).getCardId().longValue());
    }

    @Test
    void deckMode_usesOnlyDeckPool() {
        List<BizCard> cards = SprintQuizGenerator.generate(pool(), QuizMode.DECK, 10);
        assertEquals(2, cards.size());
        assertEquals(8L, cards.get(0).getCardId().longValue());
    }

    @Test
    void randomMode_usesOnlyRandomPool() {
        List<BizCard> cards = SprintQuizGenerator.generate(pool(), QuizMode.RANDOM, 2);
        assertEquals(2, cards.size());
        assertEquals(10L, cards.get(0).getCardId().longValue());
    }

    @Test
    void emptyPool_throwsClearBusinessException() {
        assertThrows(BusinessException.class,
                () -> SprintQuizGenerator.generate(new QuizCandidatePool(), QuizMode.RANDOM, 10));
    }

    @Test
    void score_formulaAndClamp() {
        assertEquals(90, SprintQuizGenerator.calculateScore(4, 1, 5));
        assertEquals(75, SprintQuizGenerator.calculateScore(1, 1, 2));
        assertEquals(0, SprintQuizGenerator.calculateScore(0, 0, 0));
    }

    @Test
    void report_aggregatesAccuracySlowestAndWrongIds() {
        BizQuizSession session = new BizQuizSession();
        session.setSessionId(99L);
        session.setMode("CHAPTER");
        session.setTotalCount(4);
        List<ReportRow> rows = Arrays.asList(
                row(1L, 2, 10, 1L, 10L),
                row(2L, 1, 40, 1L, 10L),
                row(3L, 0, 25, 2L, 20L),
                row(4L, 2, 5, 2L, 20L));

        QuizReportVO report = SprintQuizGenerator.buildReport(session, rows);

        assertEquals(4, report.getAnsweredCount());
        assertEquals(2, report.getCorrectCount());
        assertEquals(1, report.getFuzzyCount());
        assertEquals(1, report.getWrongCount());
        assertEquals(63, report.getScore()); // (2 + 0.5)/4*100 = 62.5 -> 63
        assertEquals(2, report.getChapterAccuracy().size());
        for (com.card.learn.module.learning.model.vo.ChapterAccuracyVO vo : report.getChapterAccuracy()) {
            if (vo.getChapterId() == 10L) {
                assertEquals(50.0, vo.getAccuracy(), 0.001);
            }
        }
        assertEquals(2L, report.getSlowestCards().get(0).getCardId().longValue());
        assertEquals(Collections.singletonList(3L), report.getWrongCardIds());
    }

    @Test
    void finish_syncToSm2_onlySyncsWrongAndFuzzyCards() {
        BizQuizSession session = new BizQuizSession();
        session.setSessionId(99L);
        session.setUserId(7L);
        session.setStatus(BizQuizSession.STATUS_IN_PROGRESS);
        session.setTotalCount(3);
        when(sessionMapper.selectById(99L)).thenReturn(session);
        when(itemMapper.selectReportRows(99L)).thenReturn(Arrays.asList(
                row(1L, 2, 10, 1L, 10L), row(2L, 1, 20, 1L, 10L), row(3L, 0, 30, 1L, 10L)));

        quizService.finish(7L, 99L, true);

        verify(learningService, times(2)).submitSimpleReview(any(SimpleReviewDTO.class));
        verify(sessionMapper).updateById(session);
    }

    @Test
    void finish_withoutSync_doesNotTouchSm2() {
        BizQuizSession session = new BizQuizSession();
        session.setSessionId(99L);
        session.setUserId(7L);
        session.setStatus(BizQuizSession.STATUS_IN_PROGRESS);
        session.setTotalCount(1);
        when(sessionMapper.selectById(99L)).thenReturn(session);
        when(itemMapper.selectReportRows(99L)).thenReturn(Collections.singletonList(row(1L, 0, 10, 1L, 10L)));

        quizService.finish(7L, 99L, false);

        verify(learningService, never()).submitSimpleReview(any(SimpleReviewDTO.class));
    }
}
