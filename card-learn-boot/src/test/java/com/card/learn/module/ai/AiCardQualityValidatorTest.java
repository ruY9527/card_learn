package com.card.learn.module.ai;

import com.card.learn.module.ai.model.dto.AiCardDTO;
import com.card.learn.module.ai.support.AiCardQualityValidator;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * AiCardQualityValidator 单元测试：LaTeX 校验、同批去重、泛化拦截与评分告警。
 */
class AiCardQualityValidatorTest {

    private final AiCardQualityValidator validator = new AiCardQualityValidator();

    private static final String GOOD_BACK =
            "TCP 三次握手用于在客户端与服务端之间同步初始序列号并确认双方收发能力，防止历史连接请求造成资源浪费，是可靠传输建立连接的关键步骤。";

    private AiCardDTO card(String front, String back, Integer difficulty, List<String> tags) {
        AiCardDTO dto = new AiCardDTO();
        dto.setFrontContent(front);
        dto.setBackContent(back);
        dto.setDifficultyLevel(difficulty);
        dto.setTags(tags);
        return dto;
    }

    @Test
    void evaluate_validCard_scoresFull() {
        AiCardDTO dto = card("TCP 三次握手的作用是什么？", GOOD_BACK, 3, Arrays.asList("计算机网络", "TCP"));
        validator.evaluate(dto);

        assertEquals(100, dto.getQualityScore());
        assertNotNull(dto.getWarnings());
        assertTrue(dto.getWarnings().isEmpty());
    }

    @Test
    void evaluate_shortBack_penalizedWithWarning() {
        AiCardDTO dto = card("TCP 三次握手的作用是什么？", "用于建立可靠连接", 3, Arrays.asList("TCP"));
        validator.evaluate(dto);

        assertEquals(90, dto.getQualityScore());
        assertTrue(dto.getWarnings().stream().anyMatch(w -> w.contains("解析偏短")));
    }

    @Test
    void evaluate_longBack_penalizedWithWarning() {
        StringBuilder longBack = new StringBuilder(GOOD_BACK);
        for (int i = 0; i < 15; i++) {
            longBack.append("补充说明：这是用于测试超长解析的额外文字内容。");
        }
        assertTrue(longBack.length() > 300);
        AiCardDTO dto = card("TCP 三次握手的作用是什么？", longBack.toString(), 3, Arrays.asList("TCP"));
        validator.evaluate(dto);

        assertEquals(90, dto.getQualityScore());
        assertTrue(dto.getWarnings().stream().anyMatch(w -> w.contains("解析偏长")));
    }

    @Test
    void evaluate_unbalancedDollar_warnsLatex() {
        AiCardDTO dto = card("公式 $E = mc^2 的物理意义是什么？", GOOD_BACK, 3, Arrays.asList("物理"));
        validator.evaluate(dto);

        assertEquals(85, dto.getQualityScore());
        assertTrue(dto.getWarnings().stream().anyMatch(w -> w.contains("LaTeX")));
        assertFalse(validator.hasBalancedDollar("区间 $[a, b)$ 与公式 $x^2"));
        assertTrue(validator.hasBalancedDollar("公式 $E = mc^2$ 与 $$\\int_0^1 x dx$$"));
        assertTrue(validator.hasBalancedDollar("价格 \\$100，公式 $x$"));
        assertTrue(validator.hasBalancedDollar("无公式文本"));
    }

    @Test
    void evaluate_unbalancedDollarInBack_warnsLatex() {
        String badBack = GOOD_BACK + " 其中复杂度为 $O(n)$ 且空间为 $O(1)。";
        AiCardDTO dto = card("算法空间复杂度如何分析？", badBack, 3, Arrays.asList("算法"));
        validator.evaluate(dto);

        assertTrue(dto.getWarnings().stream().anyMatch(w -> w.contains("LaTeX")));
    }

    @Test
    void isGenericFront_detectsPronounQuestions() {
        assertTrue(validator.isGenericFront("它的定义是什么？"));
        assertTrue(validator.isGenericFront("其作用是什么？"));
        assertTrue(validator.isGenericFront("该概念的含义是什么？"));
        assertTrue(validator.isGenericFront("这个原理是什么？"));
        assertFalse(validator.isGenericFront("TCP 三次握手的作用是什么？"));
        assertFalse(validator.isGenericFront("进程与线程的区别是什么？"));
    }

    @Test
    void evaluate_genericFront_penalized() {
        AiCardDTO dto = card("它的定义是什么？", GOOD_BACK, 3, Arrays.asList("概念"));
        validator.evaluate(dto);

        assertEquals(75, dto.getQualityScore());
        assertTrue(dto.getWarnings().stream().anyMatch(w -> w.contains("缺少明确主语")));
    }

    @Test
    void evaluate_tagsMissingOrTooMany_penalized() {
        AiCardDTO noTags = card("TCP 三次握手的作用是什么？", GOOD_BACK, 3, null);
        validator.evaluate(noTags);
        assertEquals(95, noTags.getQualityScore());
        assertTrue(noTags.getWarnings().stream().anyMatch(w -> w.contains("缺少标签")));

        AiCardDTO tooMany = card("TCP 三次握手的作用是什么？", GOOD_BACK, 3,
                Arrays.asList("a", "b", "c", "d"));
        validator.evaluate(tooMany);
        assertEquals(95, tooMany.getQualityScore());
        assertTrue(tooMany.getWarnings().stream().anyMatch(w -> w.contains("标签数量超过")));
    }

    @Test
    void processBatch_skipsBlankAndDeduplicatesNormalizedTitles() {
        List<AiCardDTO> raw = new ArrayList<>();
        raw.add(card("TCP 三次握手是什么？", GOOD_BACK, 3, Arrays.asList("TCP")));
        raw.add(card("tcp 三次握手是什么", GOOD_BACK, 3, Arrays.asList("TCP")));
        raw.add(card("  ", GOOD_BACK, 3, Arrays.asList("TCP")));
        raw.add(card("UDP 的首部字段有哪些？", GOOD_BACK, 3, Arrays.asList("UDP")));

        List<AiCardDTO> result = validator.processBatch(raw, 15);

        assertEquals(2, result.size());
        assertEquals("TCP 三次握手是什么？", result.get(0).getFrontContent());
        assertEquals("UDP 的首部字段有哪些？", result.get(1).getFrontContent());
        assertEquals("TCP", result.get(0).getTags().get(0));
    }

    @Test
    void processBatch_respectsMaxCardsLimit() {
        List<AiCardDTO> raw = new ArrayList<>();
        for (int i = 0; i < 5; i++) {
            raw.add(card("考点" + i + " 的核心内容是什么？", GOOD_BACK, 3, Arrays.asList("标签" + i)));
        }

        List<AiCardDTO> result = validator.processBatch(raw, 3);
        assertEquals(3, result.size());
    }

    @Test
    void processBatch_normalizesDifficultyAndTags() {
        List<AiCardDTO> raw = new ArrayList<>();
        raw.add(card("TCP 三次握手的作用是什么？", GOOD_BACK, 9, Arrays.asList(" A ", "A", "B", "C", "D")));

        List<AiCardDTO> result = validator.processBatch(raw, 15);

        assertEquals(1, result.size());
        AiCardDTO dto = result.get(0);
        assertEquals(3, dto.getDifficultyLevel());
        assertEquals(3, dto.getTags().size());
        assertEquals("A", dto.getTags().get(0));
        assertEquals("B", dto.getTags().get(1));
        assertEquals("C", dto.getTags().get(2));
        assertNotNull(dto.getQualityScore());
    }

    @Test
    void processBatch_nullOrEmpty_returnsEmptyList() {
        assertTrue(validator.processBatch(null, 15).isEmpty());
        assertTrue(validator.processBatch(new ArrayList<AiCardDTO>(), 15).isEmpty());
    }
}
