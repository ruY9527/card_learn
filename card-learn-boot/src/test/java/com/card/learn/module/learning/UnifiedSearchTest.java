package com.card.learn.module.learning;

import com.card.learn.common.exception.BusinessException;
import com.card.learn.module.learning.model.entity.BizExamQuestion;
import com.card.learn.module.learning.model.vo.UnifiedSearchVO;
import com.card.learn.module.learning.search.UnifiedSearchService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * v3.5 全局统一搜索单测：关键词长度边界、空查询兜底、分组上限钳位、真题答案剥离安全断言
 */
class UnifiedSearchTest {

    @Test
    void keywordLengthBoundary() {
        assertNull(UnifiedSearchService.normalizeKeyword(null));
        assertNull(UnifiedSearchService.normalizeKeyword("   "));
        assertEquals("页面", UnifiedSearchService.normalizeKeyword("  页面  "));
        assertThrows(BusinessException.class, () -> UnifiedSearchService.normalizeKeyword("页"));
        StringBuilder tooLong = new StringBuilder();
        for (int i = 0; i < 65; i++) tooLong.append('a');
        assertThrows(BusinessException.class, () -> UnifiedSearchService.normalizeKeyword(tooLong.toString()));
        StringBuilder maxOk = new StringBuilder();
        for (int i = 0; i < 64; i++) maxOk.append('a');
        assertEquals(64, UnifiedSearchService.normalizeKeyword(maxOk.toString()).length());
    }

    @Test
    void emptyQueryFallsBackToEmptyGroups() {
        UnifiedSearchVO vo = UnifiedSearchService.emptyResult();
        assertNotNull(vo);
        assertEquals("", vo.getKeyword());
        assertTrue(vo.getCards().isEmpty());
        assertTrue(vo.getChapters().isEmpty());
        assertTrue(vo.getQuestions().isEmpty());
    }

    @Test
    void groupCapIsClampedByHardCapAndLimit() {
        assertEquals(UnifiedSearchService.DEFAULT_LIMIT, UnifiedSearchService.clampLimit(null));
        assertEquals(1, UnifiedSearchService.clampLimit(-5));
        assertEquals(UnifiedSearchService.MAX_LIMIT, UnifiedSearchService.clampLimit(999));
        assertEquals(8, UnifiedSearchService.groupCap(10, UnifiedSearchService.CARD_CAP));
        assertEquals(5, UnifiedSearchService.groupCap(10, UnifiedSearchService.CHAPTER_CAP));
        assertEquals(5, UnifiedSearchService.groupCap(10, UnifiedSearchService.QUESTION_CAP));
        assertEquals(3, UnifiedSearchService.groupCap(3, UnifiedSearchService.CARD_CAP));
    }

    @Test
    void questionHitsNeverExposeAnswerOrAnalysis() throws Exception {
        List<BizExamQuestion> questions = new ArrayList<BizExamQuestion>();
        Map<Long, String> paperTitles = new HashMap<Long, String>();
        paperTitles.put(100L, "2025 计算机统考真题");
        for (int i = 1; i <= 8; i++) {
            BizExamQuestion q = new BizExamQuestion();
            q.setQuestionId((long) i);
            q.setPaperId(100L);
            q.setSubjectId(1L);
            q.setQuestionType("SINGLE");
            q.setStem("关于页面置换算法的描述，第 " + i + " 题");
            q.setAnswer("SECRET_ANSWER_" + i);
            q.setAnalysis("SECRET_ANALYSIS_" + i);
            questions.add(q);
        }
        List<UnifiedSearchVO.QuestionHit> hits = UnifiedSearchService.toSafeQuestionHits(questions, paperTitles, 5);
        assertEquals(5, hits.size());
        assertEquals("关于页面置换算法的描述，第 1 题", hits.get(0).getStem());
        assertEquals("2025 计算机统考真题", hits.get(0).getPaperTitle());

        String json = new ObjectMapper().writeValueAsString(hits);
        assertFalse(json.contains("answer"), "真题结果严禁包含 answer 字段");
        assertFalse(json.contains("analysis"), "真题结果严禁包含 analysis 字段");
        assertFalse(json.contains("SECRET_ANSWER"), "真题结果严禁泄露答案内容");
        assertFalse(json.contains("SECRET_ANALYSIS"), "真题结果严禁泄露解析内容");
    }
}
