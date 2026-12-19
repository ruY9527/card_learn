package com.card.learn.module.learning;

import com.card.learn.module.content.graph.SemanticDuplicateDetector;
import com.card.learn.module.content.model.entity.BizCard;
import com.card.learn.module.learning.audio.TtsTextSanitizer;
import com.card.learn.module.learning.exam.EssayGradeParser;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class V22MultimodalAndGradingTest {

    @Test
    void essayGradeParserParsesJsonClampsAndFallsBack() {
        EssayGradeParser.GradeResult parsed = EssayGradeParser.parseOrFallback(
                "{\"score\": 99, \"feedback\": \"要点完整\"}",
                "作答",
                "参考",
                new BigDecimal("10.00"));
        assertEquals(new BigDecimal("10.00"), parsed.getScoreAwarded());
        assertEquals(1, parsed.getIsCorrect());
        assertEquals("要点完整", parsed.getFeedback());

        EssayGradeParser.GradeResult overlap = EssayGradeParser.parseOrFallback(
                "not-json",
                "TCP 三次握手 用于同步序列号并确认双方收发能力",
                "TCP 三次握手 同步初始序列号 确认双方收发能力",
                new BigDecimal("10.00"));
        assertTrue(overlap.getScoreAwarded().compareTo(new BigDecimal("6.00")) >= 0);
        assertEquals(1, overlap.getIsCorrect());

        EssayGradeParser.GradeResult empty = EssayGradeParser.gradeByKeywordOverlap(
                "   ", "参考答案", new BigDecimal("10.00"));
        assertEquals(new BigDecimal("0.00"), empty.getScoreAwarded());
        assertEquals(0, empty.getIsCorrect());
    }

    @Test
    void semanticDuplicateDetectorFindsHighSimilarityPair() {
        BizCard c1 = card(1L, "TCP 三次握手的过程是什么", "SYN, SYN-ACK, ACK 建立连接");
        BizCard c2 = card(2L, "TCP 三次握手连接建立步骤", "SYN 与 SYN-ACK 与 ACK");
        BizCard c3 = card(3L, "B+树的插入分裂过程", "节点关键字超过阶数则分裂");

        List<SemanticDuplicateDetector.CardPairSuggestion> pairs =
                SemanticDuplicateDetector.detectPairs(Arrays.asList(c1, c2, c3), 0.30, 10);
        assertFalse(pairs.isEmpty());
        assertEquals(Long.valueOf(1L), pairs.get(0).getSourceCardId());
        assertEquals(Long.valueOf(2L), pairs.get(0).getTargetCardId());
    }

    @Test
    void ttsTextSanitizerStripsMarkdownClozeAndLatex() {
        String raw = "### {{c1::三次握手::TCP}} 的复杂度是 $O(1)$ ```code block```";
        String speech = TtsTextSanitizer.toSpeechText(raw);
        assertTrue(speech.contains("三次握手"));
        assertFalse(speech.contains("###"));
        assertFalse(speech.contains("{{"));
        assertFalse(speech.contains("$"));
        assertTrue(speech.contains("代码示例略"));
        assertEquals(5, TtsTextSanitizer.suggestPauseSeconds(speech));
    }

    private static BizCard card(Long id, String front, String back) {
        BizCard c = new BizCard();
        c.setCardId(id);
        c.setSubjectId(1L);
        c.setFrontContent(front);
        c.setBackContent(back);
        return c;
    }
}
