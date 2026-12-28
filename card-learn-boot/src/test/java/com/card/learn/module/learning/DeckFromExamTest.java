package com.card.learn.module.learning;

import com.card.learn.common.constant.ExamAttemptStatus;
import com.card.learn.common.exception.BusinessException;
import com.card.learn.module.content.service.IBizCardService;
import com.card.learn.module.learning.mapper.BizExamAnswerMapper;
import com.card.learn.module.learning.mapper.BizExamAttemptMapper;
import com.card.learn.module.learning.mapper.BizExamQuestionMapper;
import com.card.learn.module.learning.mapper.BizUserDeckCardMapper;
import com.card.learn.module.learning.mapper.BizUserDeckMapper;
import com.card.learn.module.learning.mapper.BizUserFavoriteMapper;
import com.card.learn.module.learning.mapper.WrongBookMapper;
import com.card.learn.module.learning.model.entity.BizExamAnswer;
import com.card.learn.module.learning.model.entity.BizExamAttempt;
import com.card.learn.module.learning.model.entity.BizExamQuestion;
import com.card.learn.module.learning.model.entity.BizUserDeck;
import com.card.learn.module.learning.model.vo.UserDeckVO;
import com.card.learn.module.learning.service.impl.UserDeckServiceImpl;
import com.card.learn.module.learning.support.UserDeckPackSupport;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Arrays;
import java.util.Collections;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.when;

/**
 * v4.7 模考错题一键打包专项卡组单测
 */
@ExtendWith(MockitoExtension.class)
class DeckFromExamTest {

    @Mock private BizUserDeckMapper deckMapper;
    @Mock private BizUserDeckCardMapper deckCardMapper;
    @Mock private WrongBookMapper wrongBookMapper;
    @Mock private BizUserFavoriteMapper favoriteMapper;
    @Mock private BizExamAttemptMapper examAttemptMapper;
    @Mock private BizExamAnswerMapper examAnswerMapper;
    @Mock private BizExamQuestionMapper examQuestionMapper;
    @Mock private IBizCardService cardService;

    private UserDeckServiceImpl service;

    @BeforeEach
    void setUp() {
        UserDeckPackSupport packSupport = new UserDeckPackSupport(deckMapper, deckCardMapper, cardService);
        service = new UserDeckServiceImpl(
                deckMapper, deckCardMapper, wrongBookMapper, favoriteMapper,
                examAttemptMapper, examAnswerMapper, examQuestionMapper, packSupport);
    }

    private BizExamAttempt attempt(Long id, Long userId, String status) {
        BizExamAttempt a = new BizExamAttempt();
        a.setAttemptId(id);
        a.setUserId(userId);
        a.setStatus(status);
        return a;
    }

    @Test
    void packsDistinctRelatedCardsFromSubmittedWrongAnswers() {
        when(examAttemptMapper.selectById(10L)).thenReturn(attempt(10L, 7L, ExamAttemptStatus.SUBMITTED.getCode()));
        BizExamAnswer a1 = new BizExamAnswer();
        a1.setQuestionId(101L);
        a1.setIsCorrect(0);
        BizExamAnswer a2 = new BizExamAnswer();
        a2.setQuestionId(102L);
        a2.setIsCorrect(0);
        BizExamAnswer a3 = new BizExamAnswer();
        a3.setQuestionId(103L);
        a3.setIsCorrect(0);
        when(examAnswerMapper.selectList(any())).thenReturn(Arrays.asList(a1, a2, a3));

        BizExamQuestion q1 = new BizExamQuestion();
        q1.setRelatedCardId(1001L);
        BizExamQuestion q2 = new BizExamQuestion();
        q2.setRelatedCardId(1001L); // duplicate card
        BizExamQuestion q3 = new BizExamQuestion();
        q3.setRelatedCardId(null);  // no linked card
        when(examQuestionMapper.selectBatchIds(any())).thenReturn(Arrays.asList(q1, q2, q3));

        when(deckMapper.selectCount(any())).thenReturn(0L);
        doAnswer(inv -> {
            BizUserDeck d = inv.getArgument(0);
            d.setDeckId(88L);
            return 1;
        }).when(deckMapper).insert(any(BizUserDeck.class));

        UserDeckVO vo = service.createFromExamAttempt(7L, 10L);
        assertEquals(88L, vo.getDeckId());
        assertEquals(1, vo.getCardCount());
        assertEquals(0, vo.getIsPublic());
    }

    @Test
    void rejectsOtherUsersAttempt() {
        when(examAttemptMapper.selectById(10L)).thenReturn(attempt(10L, 99L, ExamAttemptStatus.SUBMITTED.getCode()));
        assertThrows(BusinessException.class, () -> service.createFromExamAttempt(7L, 10L));
    }

    @Test
    void rejectsInProgressAttempt() {
        when(examAttemptMapper.selectById(10L)).thenReturn(attempt(10L, 7L, ExamAttemptStatus.IN_PROGRESS.getCode()));
        assertThrows(BusinessException.class, () -> service.createFromExamAttempt(7L, 10L));
    }

    @Test
    void rejectsWhenNoLinkedWrongCards() {
        when(examAttemptMapper.selectById(10L)).thenReturn(attempt(10L, 7L, ExamAttemptStatus.SUBMITTED.getCode()));
        when(examAnswerMapper.selectList(any())).thenReturn(Collections.emptyList());
        assertThrows(BusinessException.class, () -> service.createFromExamAttempt(7L, 10L));
    }
}
