package com.card.learn.module.question;

import com.card.learn.module.content.model.entity.BizCard;
import com.card.learn.module.content.service.IBizCardService;
import com.card.learn.module.content.service.IBizSubjectService;
import com.card.learn.module.incentive.service.IIncentiveService;
import com.card.learn.module.incentive.service.StreakService;
import com.card.learn.module.learning.model.entity.BizUserProgress;
import com.card.learn.module.learning.service.IBizUserProgressService;
import com.card.learn.module.learning.service.IExamPaperService;
import com.card.learn.module.question.converter.QuestionConverter;
import com.card.learn.module.question.mapper.BizExamPaperQuestionMapper;
import com.card.learn.module.question.mapper.BizQuestionAttemptMapper;
import com.card.learn.module.question.mapper.BizQuestionCardRelMapper;
import com.card.learn.module.question.mapper.BizQuestionMapper;
import com.card.learn.module.question.mapper.BizQuestionMaterialMapper;
import com.card.learn.module.question.mapper.BizQuestionSourceMapper;
import com.card.learn.module.question.mapper.BizUserQuestionStatMapper;
import com.card.learn.module.question.model.dto.QuestionAttemptDTO;
import com.card.learn.module.question.model.dto.QuestionSaveDTO;
import com.card.learn.module.question.model.entity.BizQuestion;
import com.card.learn.module.question.model.entity.BizQuestionCardRel;
import com.card.learn.module.question.model.vo.CardExamMetaVO;
import com.card.learn.module.question.model.vo.QuestionAttemptResultVO;
import com.card.learn.module.question.model.vo.QuestionCardLinkVO;
import com.card.learn.module.question.service.impl.QuestionAiBridgeServiceImpl;
import com.card.learn.module.question.service.impl.QuestionBankServiceImpl;
import com.card.learn.module.question.service.impl.QuestionClosedLoopHelper;
import com.card.learn.module.question.service.impl.QuestionDrillHelper;
import com.card.learn.module.question.service.impl.QuestionImportAndLinkHelper;
import com.card.learn.module.question.service.impl.QuestionSourceMaterialHelper;
import com.card.learn.module.question.support.QuestionHydrationSupport;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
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
    private BizExamPaperQuestionMapper paperQuestionMapper;
    @Mock
    private QuestionConverter questionConverter;
    @Mock
    private IBizCardService cardService;
    @Mock
    private IBizSubjectService subjectService;
    @Mock
    private IBizUserProgressService userProgressService;
    @Mock
    private IExamPaperService examPaperService;
    @Mock
    private IIncentiveService incentiveService;
    @Mock
    private StreakService streakService;

    private QuestionBankServiceImpl service;

    @BeforeEach
    void setUp() {
        ObjectMapper objectMapper = new ObjectMapper();
        QuestionHydrationSupport hydrationSupport = new QuestionHydrationSupport(
                sourceMapper, materialMapper, questionMapper, cardRelMapper, userStatMapper,
                questionConverter, cardService, subjectService, userProgressService, objectMapper
        );
        QuestionSourceMaterialHelper sourceMaterialHelper = new QuestionSourceMaterialHelper(
                sourceMapper, materialMapper, questionMapper, questionConverter, subjectService, hydrationSupport
        );
        QuestionClosedLoopHelper closedLoopHelper = new QuestionClosedLoopHelper(
                questionMapper, sourceMapper, cardRelMapper, attemptMapper, userStatMapper,
                cardService, userProgressService, incentiveService, streakService
        );
        QuestionDrillHelper drillHelper = new QuestionDrillHelper(
                sourceMapper, questionMapper, cardRelMapper, attemptMapper, userStatMapper,
                questionConverter, cardService, userProgressService, hydrationSupport, closedLoopHelper
        );
        QuestionImportAndLinkHelper importAndLinkHelper = new QuestionImportAndLinkHelper(
                questionMapper, cardRelMapper, paperQuestionMapper, cardService, examPaperService,
                hydrationSupport, objectMapper
        );
        service = new QuestionBankServiceImpl(
                sourceMapper, questionMapper, cardRelMapper,
                hydrationSupport, sourceMaterialHelper, drillHelper, importAndLinkHelper, closedLoopHelper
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

    @Test
    void parseMarkdownQuestions_parsesSingleAndMultipleBlocks() {
        String md = "### 下列哪种排序在最坏情况下时间复杂度为 O(n^2)？\n"
                + "A. 归并排序\n"
                + "B. 快速排序\n"
                + "C. 堆排序\n"
                + "答案：B\n"
                + "解析：初始有序时快排退化为 O(n^2)\n"
                + "---\n"
                + "题型：多选\n"
                + "关于 B+ 树说法正确的有？\n"
                + "A. 叶结点顺序链接\n"
                + "B. 支持范围查找\n"
                + "答案：A,B\n";

        List<QuestionSaveDTO> parsed = QuestionBankServiceImpl.parseMarkdownQuestions(md, 1L, 9001L);
        assertEquals(2, parsed.size());
        assertEquals("SINGLE", parsed.get(0).getQuestionType());
        assertEquals("B", parsed.get(0).getAnswer());
        assertEquals(3, parsed.get(0).getOptions().size());
        assertEquals("MULTIPLE", parsed.get(1).getQuestionType());
        assertEquals("A,B", parsed.get(1).getAnswer());
    }

    @Test
    void getCardExamMetaMap_aggregatesRealExamYears() {
        Map<String, Object> r1 = new HashMap<String, Object>();
        r1.put("cardId", 17L);
        r1.put("questionId", 9219L);
        r1.put("sourceType", "UNIFIED_EXAM");
        r1.put("examYear", 2024);

        Map<String, Object> r2 = new HashMap<String, Object>();
        r2.put("cardId", 17L);
        r2.put("questionId", 9220L);
        r2.put("sourceType", "WORKBOOK");
        r2.put("examYear", 2025);

        when(questionMapper.selectCardExamMetaRows(Collections.singletonList(17L)))
                .thenReturn(Arrays.asList(r1, r2));

        Map<Long, CardExamMetaVO> metaMap = service.getCardExamMetaMap(Collections.singletonList(17L));
        CardExamMetaVO meta = metaMap.get(17L);
        assertEquals(Integer.valueOf(2), meta.getTotalCount());
        assertEquals(Integer.valueOf(1), meta.getRealExamCount());
        assertEquals(Integer.valueOf(2024), meta.getLatestExamYear());
    }

    @Test
    void demoteCardForReview_resetsMasteredCardToStatusZero() {
        BizCard card = new BizCard();
        card.setCardId(5L);
        BizUserProgress existing = new BizUserProgress();
        existing.setUserId(10L);
        existing.setCardId(5L);
        existing.setStatus(2);
        existing.setFailStreak(1);

        when(cardService.getById(5L)).thenReturn(card);
        when(userProgressService.getByUserIdAndCardId(10L, 5L)).thenReturn(existing);

        service.demoteCardForReview(5L, 10L);

        ArgumentCaptor<BizUserProgress> captor = ArgumentCaptor.forClass(BizUserProgress.class);
        verify(userProgressService).updateProgress(captor.capture());
        assertEquals(Integer.valueOf(0), captor.getValue().getStatus());
        assertEquals(Integer.valueOf(2), captor.getValue().getFailStreak());
    }

    @Test
    void extractJsonPayload_stripsMarkdownCodeFence() {
        String raw = "```json\n[{\"stem\":\"test\"}]\n```";
        assertEquals("[{\"stem\":\"test\"}]", QuestionAiBridgeServiceImpl.extractJsonPayload(raw));
    }

    @Test
    void submitAttempt_wrongAnswerMatchesDistractorAutoDemotesAndAwardsStreakExp() {
        BizQuestion q = new BizQuestion();
        q.setQuestionId(200L);
        q.setQuestionType("SINGLE");
        q.setAnswer("A");
        q.setAttemptCount(0);
        q.setCorrectCount(0);

        BizQuestionCardRel distractorRel = new BizQuestionCardRel();
        distractorRel.setRelId(1L);
        distractorRel.setQuestionId(200L);
        distractorRel.setCardId(88L);
        distractorRel.setRelationRole("DISTRACTOR");
        distractorRel.setOptionKey("B");
        distractorRel.setAuditStatus("APPROVED");

        BizCard card = new BizCard();
        card.setCardId(88L);
        card.setFrontContent("进程与线程区别");

        BizUserProgress mastered = new BizUserProgress();
        mastered.setUserId(7L);
        mastered.setCardId(88L);
        mastered.setStatus(2);
        mastered.setRepetitions(3);

        QuestionCardLinkVO distractorVo = new QuestionCardLinkVO();
        distractorVo.setRelId(1L);
        distractorVo.setQuestionId(200L);
        distractorVo.setCardId(88L);
        distractorVo.setRelationRole("DISTRACTOR");
        distractorVo.setOptionKey("B");
        distractorVo.setAuditStatus("APPROVED");

        when(questionMapper.selectById(200L)).thenReturn(q);
        when(cardRelMapper.selectByQuestionIds(Collections.singletonList(200L), true))
                .thenReturn(Collections.singletonList(distractorRel));
        when(questionConverter.toCardLinkVO(distractorRel)).thenReturn(distractorVo);
        when(cardService.listByIds(any())).thenReturn(Collections.singletonList(card));
        when(userProgressService.list(any())).thenReturn(Collections.singletonList(mastered));
        when(userProgressService.getByUserIdAndCardId(7L, 88L)).thenReturn(mastered);

        QuestionAttemptDTO dto = new QuestionAttemptDTO();
        dto.setUserAnswer("B");
        dto.setAutoDemoteOnWrong(Boolean.TRUE);

        QuestionAttemptResultVO res = service.submitAttempt(200L, 7L, dto);

        assertEquals(Integer.valueOf(0), res.getIsCorrect());
        assertEquals(1, res.getMatchedDistractorCards().size());
        assertEquals(Long.valueOf(88L), res.getMatchedDistractorCards().get(0).getCardId());
        assertEquals(Collections.singletonList(88L), res.getAutoDemotedCardIds());
        assertEquals(Integer.valueOf(2), res.getExpAwarded());
        verify(streakService).recordStudy(7L);
        verify(userProgressService).updateById(any(BizUserProgress.class));
    }

    @Test
    void submitAttempt_correctAnswerReinforcesPrimaryCardAndAwardsExp() {
        BizQuestion q = new BizQuestion();
        q.setQuestionId(201L);
        q.setQuestionType("SINGLE");
        q.setAnswer("C");
        q.setAttemptCount(0);
        q.setCorrectCount(0);

        BizQuestionCardRel primaryRel = new BizQuestionCardRel();
        primaryRel.setRelId(2L);
        primaryRel.setQuestionId(201L);
        primaryRel.setCardId(99L);
        primaryRel.setRelationRole("PRIMARY");
        primaryRel.setAuditStatus("APPROVED");

        BizCard card = new BizCard();
        card.setCardId(99L);
        card.setFrontContent("虚拟内存页面置换算法");

        BizUserProgress existing = new BizUserProgress();
        existing.setUserId(7L);
        existing.setCardId(99L);
        existing.setStatus(2);
        existing.setRepetitions(4);

        QuestionCardLinkVO primaryVo = new QuestionCardLinkVO();
        primaryVo.setRelId(2L);
        primaryVo.setQuestionId(201L);
        primaryVo.setCardId(99L);
        primaryVo.setRelationRole("PRIMARY");
        primaryVo.setAuditStatus("APPROVED");

        when(questionMapper.selectById(201L)).thenReturn(q);
        when(cardRelMapper.selectByQuestionIds(Collections.singletonList(201L), true))
                .thenReturn(Collections.singletonList(primaryRel));
        when(questionConverter.toCardLinkVO(primaryRel)).thenReturn(primaryVo);
        when(cardService.listByIds(any())).thenReturn(Collections.singletonList(card));
        when(userProgressService.list(any())).thenReturn(Collections.singletonList(existing));
        when(userProgressService.getByUserIdAndCardId(7L, 99L)).thenReturn(existing);

        QuestionAttemptDTO dto = new QuestionAttemptDTO();
        dto.setUserAnswer("C");

        QuestionAttemptResultVO res = service.submitAttempt(201L, 7L, dto);

        assertEquals(Integer.valueOf(1), res.getIsCorrect());
        assertEquals(Collections.singletonList("虚拟内存页面置换算法"), res.getReinforcedCardTitles());
        assertEquals(Integer.valueOf(5), res.getExpAwarded());
        verify(streakService).recordStudy(7L);
    }
}
