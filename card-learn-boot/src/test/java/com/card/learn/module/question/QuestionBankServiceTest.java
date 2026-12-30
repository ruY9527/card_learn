package com.card.learn.module.question;

import com.card.learn.module.content.model.entity.BizCard;
import com.card.learn.module.content.service.IBizCardService;
import com.card.learn.module.content.service.IBizSubjectService;
import com.card.learn.module.learning.model.entity.BizUserProgress;
import com.card.learn.module.learning.service.IBizUserProgressService;
import com.card.learn.module.question.converter.QuestionConverter;
import com.card.learn.module.question.mapper.BizQuestionAttemptMapper;
import com.card.learn.module.question.mapper.BizQuestionCardRelMapper;
import com.card.learn.module.question.mapper.BizQuestionMapper;
import com.card.learn.module.question.mapper.BizQuestionMaterialMapper;
import com.card.learn.module.question.mapper.BizQuestionSourceMapper;
import com.card.learn.module.question.mapper.BizUserQuestionStatMapper;
import com.card.learn.module.question.model.dto.QuestionAttemptDTO;
import com.card.learn.module.question.model.entity.BizQuestion;
import com.card.learn.module.question.model.entity.BizQuestionCardRel;
import com.card.learn.module.question.model.vo.QuestionAttemptResultVO;
import com.card.learn.module.question.model.vo.QuestionCardLinkVO;
import com.card.learn.module.question.service.impl.QuestionBankServiceImpl;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

/**
 * v7.2 统一题库判分、指纹去重、智能推荐与假会预警单元测试
 */
@ExtendWith(MockitoExtension.class)
class QuestionBankServiceTest {

    @Mock
    private BizQuestionSourceMapper sourceMapper;
    @Mock
    private BizQuestionMaterialMapper materialMapper;
    @Mock
    private BizQuestionMapper questionMapper;
    @Mock
    private BizQuestionCardRelMapper cardRelMapper;
    @Mock
    private BizQuestionAttemptMapper attemptMapper;
    @Mock
    private BizUserQuestionStatMapper userStatMapper;
    @Mock
    private QuestionConverter questionConverter;
    @Mock
    private IBizCardService cardService;
    @Mock
    private IBizSubjectService subjectService;
    @Mock
    private IBizUserProgressService userProgressService;

    private QuestionBankServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new QuestionBankServiceImpl(
                sourceMapper,
                materialMapper,
                questionMapper,
                cardRelMapper,
                attemptMapper,
                userStatMapper,
                questionConverter,
                cardService,
                subjectService,
                userProgressService,
                new ObjectMapper()
        );
    }

    @Test
    void gradeAnswer_handlesSingleMultipleJudgeAndFillBlank() {
        assertTrue(QuestionBankServiceImpl.gradeAnswer("SINGLE", "B", " b "));
        assertFalse(QuestionBankServiceImpl.gradeAnswer("SINGLE", "B", "C"));

        assertTrue(QuestionBankServiceImpl.gradeAnswer("MULTIPLE", "A,C", "c a"));
        assertTrue(QuestionBankServiceImpl.gradeAnswer("MULTIPLE", "A,C,D", "DCA"));
        assertFalse(QuestionBankServiceImpl.gradeAnswer("MULTIPLE", "A,C", "A,B"));

        assertTrue(QuestionBankServiceImpl.gradeAnswer("JUDGE", "正确", "T"));
        assertTrue(QuestionBankServiceImpl.gradeAnswer("JUDGE", "F", "错误"));
        assertFalse(QuestionBankServiceImpl.gradeAnswer("JUDGE", "正确", "错误"));

        assertTrue(QuestionBankServiceImpl.gradeAnswer("FILL_BLANK", "O(nlogn)||O(n log n)", "o(n log n)"));
        assertFalse(QuestionBankServiceImpl.gradeAnswer("FILL_BLANK", "O(nlogn)", "O(n^2)"));
    }

    @Test
    void computeContentHash_normalizesWhitespaceAndCase() {
        String h1 = QuestionBankServiceImpl.computeContentHash(1L, "快速排序的 最坏时间复杂度是？", "[{\"key\":\"A\"}]");
        String h2 = QuestionBankServiceImpl.computeContentHash(1L, "快速排序的最坏时间复杂度是？", "[{\"key\":\"a\"}]");
        String h3 = QuestionBankServiceImpl.computeContentHash(2L, "快速排序的最坏时间复杂度是？", "[{\"key\":\"a\"}]");
        assertEquals(h1, h2);
        assertNotEquals(h1, h3);
        assertEquals(64, h1.length());
    }

    @Test
    void submitAttempt_triggersFakeMasteryWarningWhenWrongOnMasteredCard() {
        BizQuestion q = new BizQuestion();
        q.setQuestionId(101L);
        q.setSubjectId(1L);
        q.setQuestionType("SINGLE");
        q.setStem("下列关于快速排序最坏时间复杂度的说法正确的是？");
        q.setAnswer("C");
        q.setAnalysis("初始有序时划分极不平衡，退化为 O(n^2)");
        q.setAttemptCount(0);
        q.setCorrectCount(0);

        BizQuestionCardRel rel = new BizQuestionCardRel();
        rel.setRelId(1L);
        rel.setQuestionId(101L);
        rel.setCardId(2L);
        rel.setRelationRole("PRIMARY");
        rel.setWeight(BigDecimal.ONE);
        rel.setAuditStatus("APPROVED");

        BizCard card = new BizCard();
        card.setCardId(2L);
        card.setSubjectId(1L);
        card.setFrontContent("快速排序的原理与时间复杂度");

        BizUserProgress progress = new BizUserProgress();
        progress.setUserId(10L);
        progress.setCardId(2L);
        progress.setStatus(2); // 已掌握

        QuestionCardLinkVO mappedLink = new QuestionCardLinkVO();
        mappedLink.setRelId(1L);
        mappedLink.setQuestionId(101L);
        mappedLink.setCardId(2L);
        mappedLink.setRelationRole("PRIMARY");

        when(questionMapper.selectById(101L)).thenReturn(q);
        when(userStatMapper.selectOne(any())).thenReturn(null);
        when(cardRelMapper.selectByQuestionIds(Collections.singletonList(101L), true))
                .thenReturn(Collections.singletonList(rel));
        when(cardService.listByIds(any())).thenReturn(Collections.singletonList(card));
        when(userProgressService.list(any())).thenReturn(Collections.singletonList(progress));
        when(subjectService.list()).thenReturn(Collections.emptyList());
        when(questionConverter.toCardLinkVO(eq(rel))).thenReturn(mappedLink);

        QuestionAttemptDTO dto = new QuestionAttemptDTO();
        dto.setUserAnswer("A");
        dto.setPracticeScene("BANK_DRILL");
        dto.setMistakeReasonTag("CONCEPT_BLUR");

        QuestionAttemptResultVO res = service.submitAttempt(101L, 10L, dto);

        assertEquals(Integer.valueOf(0), res.getIsCorrect());
        assertTrue(Boolean.TRUE.equals(res.getFakeMasteryWarning()));
        assertEquals(Collections.singletonList(2L), res.getFakeMasteryCardIds());
        assertEquals(Collections.singletonList("快速排序的原理与时间复杂度"), res.getFakeMasteryCardTitles());
    }

    @Test
    void suggestCardLinks_ranksBestMatchingCardFirst() {
        BizQuestion q = new BizQuestion();
        q.setQuestionId(200L);
        q.setSubjectId(4L);
        q.setStem("在 TCP 三次握手建立连接过程中，服务端收到 SYN 后回复什么标志位？");
        q.setAnalysis("TCP 三次握手依次发送 SYN、SYN+ACK、ACK。");

        BizCard cardTcp = new BizCard();
        cardTcp.setCardId(17L);
        cardTcp.setSubjectId(4L);
        cardTcp.setFrontContent("TCP三次握手的过程是什么？");
        cardTcp.setBackContent("客户端发送SYN，服务端回复SYN+ACK，客户端回复ACK。");

        BizCard cardHttp = new BizCard();
        cardHttp.setCardId(21L);
        cardHttp.setSubjectId(4L);
        cardHttp.setFrontContent("HTTP常见状态码有哪些？");
        cardHttp.setBackContent("200成功，301永久重定向，404未找到，502网关错误。");

        when(questionMapper.selectById(200L)).thenReturn(q);
        when(cardService.list(any())).thenReturn(Arrays.asList(cardHttp, cardTcp));
        when(cardRelMapper.selectList(any())).thenReturn(Collections.emptyList());
        when(subjectService.list()).thenReturn(Collections.emptyList());

        List<QuestionCardLinkVO> suggestions = service.suggestCardLinks(200L, 3, false, 1L);
        assertFalse(suggestions.isEmpty());
        assertEquals(Long.valueOf(17L), suggestions.get(0).getCardId());
        assertEquals("PRIMARY", suggestions.get(0).getRelationRole());
    }
}
