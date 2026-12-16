package com.card.learn.module.content;

import com.card.learn.common.exception.BusinessException;
import com.card.learn.module.content.util.ClozeSyntaxUtil;
import com.card.learn.module.content.util.ClozeSyntaxUtil.ClozeBlank;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 挖空语法单元测试：标准/简写语法、LaTeX 共存、未闭合拦截、纯文本题干生成。
 */
class ClozeSyntaxUtilTest {

    @Test
    void standardCloze_parsesAnswer() {
        List<ClozeBlank> blanks = ClozeSyntaxUtil.parseBlanks("TCP 的中文名称是 {{c1::传输控制协议}}");
        assertEquals(1, blanks.size());
        assertEquals("c1", blanks.get(0).getKey());
        assertEquals("传输控制协议", blanks.get(0).getAnswer());
        assertNull(blanks.get(0).getHint());
    }

    @Test
    void standardClozeWithHint_parsesHint() {
        List<ClozeBlank> blanks = ClozeSyntaxUtil.parseBlanks("{{c2::TCP::传输控制协议}} 位于传输层");
        assertEquals(1, blanks.size());
        assertEquals("c2", blanks.get(0).getKey());
        assertEquals("TCP", blanks.get(0).getAnswer());
        assertEquals("传输控制协议", blanks.get(0).getHint());
    }

    @Test
    void shorthandCloze_treatedAsFirstBlank() {
        List<ClozeBlank> blanks = ClozeSyntaxUtil.parseBlanks("IP 协议位于 {{网络层}}");
        assertEquals(1, blanks.size());
        assertNull(blanks.get(0).getKey());
        assertEquals("网络层", blanks.get(0).getAnswer());
        assertEquals(0, blanks.get(0).getIndex());
    }

    @Test
    void multipleBlanks_keepOrderAndIndex() {
        List<ClozeBlank> blanks = ClozeSyntaxUtil.parseBlanks("{{c1::A}} 与 {{c2::B::提示B}}");
        assertEquals(2, blanks.size());
        assertEquals(0, blanks.get(0).getIndex());
        assertEquals(1, blanks.get(1).getIndex());
        assertEquals("A", blanks.get(0).getAnswer());
        assertEquals("提示B", blanks.get(1).getHint());
        assertEquals(2, ClozeSyntaxUtil.countBlanks("{{c1::A}} 与 {{c2::B::提示B}}"));
    }

    @Test
    void latexSingleBraces_areNotMistakenForCloze() {
        String content = "计算 $\\frac{a}{b}$ 与 $$2^{10}$$ 的值，答案是 {{c1::结果}}";
        assertEquals(1, ClozeSyntaxUtil.countBlanks(content));
        ClozeSyntaxUtil.validateClozeContent(content);
    }

    @Test
    void latexDoubleBraces_areMaskedBeforeParsing() {
        // 公式内即使出现 {{y}} 也不能被当成挖空
        String content = "$$x^{{y}}$$ 以及 {{c1::答案}}";
        assertEquals(1, ClozeSyntaxUtil.countBlanks(content));
        ClozeSyntaxUtil.validateClozeContent(content);
    }

    @Test
    void unclosedCloze_isRejected() {
        assertThrows(BusinessException.class,
                () -> ClozeSyntaxUtil.validateClozeContent("这是一道 {{c1::未闭合的题目"));
    }

    @Test
    void emptyCloze_isRejected() {
        assertThrows(BusinessException.class, () -> ClozeSyntaxUtil.validateClozeContent("{{}}"));
        assertThrows(BusinessException.class, () -> ClozeSyntaxUtil.validateClozeContent("没有挖空的题目"));
    }

    @Test
    void qaCard_skipsClozeValidation() {
        ClozeSyntaxUtil.validateClozeContent("普通问答题 {{不是挖空", "QA");
        assertTrue(ClozeSyntaxUtil.countBlanks("普通问答题 {{不是挖空") >= 0);
    }

    @Test
    void stripToPlainQuestion_replacesBlanksWithHintOrPlaceholder() {
        String plain = ClozeSyntaxUtil.stripToPlainQuestion("{{c1::TCP::传输控制协议}} 是 {{传输层协议}}");
        assertEquals("[传输控制协议] 是 [___]", plain);
    }

    @Test
    void stripToPlainQuestion_keepsLatexUntouched() {
        String plain = ClozeSyntaxUtil.stripToPlainQuestion("$\\frac{a}{b}$ = {{c1::比值}}");
        assertEquals("$\\frac{a}{b}$ = [___]", plain);
    }

    @Test
    void wrapAsCloze_wrapsSelectedText() {
        assertEquals("{{c1::OSI七层模型}}", ClozeSyntaxUtil.wrapAsCloze(" OSI七层模型 "));
        assertEquals("", ClozeSyntaxUtil.wrapAsCloze("   "));
    }
}
