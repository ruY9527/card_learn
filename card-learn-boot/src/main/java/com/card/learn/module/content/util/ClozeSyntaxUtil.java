package com.card.learn.module.content.util;

import com.card.learn.common.exception.BusinessException;
import lombok.Data;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 挖空卡片语法工具（v1.6，纯静态无 Spring 依赖）。
 *
 * <p>支持语法：</p>
 * <ul>
 *   <li>标准：{{c1::答案}} / {{c1::答案::提示词}}</li>
 *   <li>简写：{{答案}}（自动视为 c1）</li>
 * </ul>
 * <p>LaTeX 保护：先把 $...$ / $$...$$ 区间等长遮蔽为空格，再解析挖空。
 * 因此 \frac{a}{b}、2^{10} 这类单层大括号以及公式内的双大括号均不会被误伤。</p>
 */
public final class ClozeSyntaxUtil {

    /** 双大括号挖空；内部不接受大括号，避免与 LaTeX 冲突 */
    private static final Pattern CLOZE_PATTERN =
            Pattern.compile("\\{\\{\\s*(?:(c\\d+)\\s*::\\s*)?([^{}]+?)(?:\\s*::\\s*([^{}]*?))?\\s*\\}\\}");

    private ClozeSyntaxUtil() {}

    /** 单个挖空的解析结果，start/end 为其在原文中的字符区间 */
    @Data
    public static class ClozeBlank {
        private final int index;
        private final String key;
        private final String answer;
        private final String hint;
        private final int start;
        private final int end;

        public ClozeBlank(int index, String key, String answer, String hint, int start, int end) {
            this.index = index;
            this.key = key;
            this.answer = answer;
            this.hint = hint;
            this.start = start;
            this.end = end;
        }
    }

    /**
     * 解析全部有效挖空（按出现顺序），LaTeX 区间跳过。
     */
    public static List<ClozeBlank> parseBlanks(String content) {
        List<ClozeBlank> blanks = new ArrayList<ClozeBlank>();
        if (content == null || content.length() == 0) {
            return blanks;
        }
        String masked = maskLatex(content);
        Matcher matcher = CLOZE_PATTERN.matcher(masked);
        int index = 0;
        while (matcher.find()) {
            String key = matcher.group(1);
            String answer = matcher.group(2) == null ? "" : matcher.group(2).trim();
            String hint = trimToNull(matcher.group(3));
            blanks.add(new ClozeBlank(index++, key, answer, hint, matcher.start(), matcher.end()));
        }
        return blanks;
    }

    /**
     * 统计挖空数量。
     */
    public static int countBlanks(String content) {
        return parseBlanks(content).size();
    }

    /**
     * 校验挖空卡内容合法性；非法时抛 {@link BusinessException}。
     * 问答卡不做挖空校验（原样兼容存量内容）。
     */
    public static void validateClozeContent(String content, String cardType) {
        if (!"CLOZE".equalsIgnoreCase(cardType == null ? "" : cardType.trim())) {
            return;
        }
        if (content == null || content.trim().length() == 0) {
            throw new BusinessException("挖空卡的正面内容不能为空");
        }
        List<ClozeBlank> blanks = parseBlanks(content);
        if (blanks.isEmpty()) {
            throw new BusinessException("挖空卡至少需要包含一个 {{c1::答案}} 格式的挖空");
        }
        for (ClozeBlank blank : blanks) {
            if (blank.getAnswer().length() == 0) {
                throw new BusinessException("挖空答案不能为空");
            }
        }
        if (hasUnclosedBraces(content)) {
            throw new BusinessException("挖空括号未闭合，请检查 {{ 与 }} 是否成对");
        }
    }

    /**
     * 校验挖空卡内容合法性（默认卡片类型为 CLOZE）。
     */
    public static void validateClozeContent(String content) {
        validateClozeContent(content, "CLOZE");
    }

    /**
     * 生成列表/搜索用的纯文本问题：挖空替换为 [提示] 或 [___]，LaTeX 原样保留。
     */
    public static String stripToPlainQuestion(String content) {
        if (content == null || content.length() == 0) {
            return "";
        }
        List<ClozeBlank> blanks = parseBlanks(content);
        if (blanks.isEmpty()) {
            return content;
        }
        StringBuilder builder = new StringBuilder(content);
        for (int i = blanks.size() - 1; i >= 0; i--) {
            ClozeBlank blank = blanks.get(i);
            String label = blank.getHint() == null ? "[___]" : "[" + blank.getHint() + "]";
            builder.replace(blank.getStart(), blank.getEnd(), label);
        }
        return builder.toString();
    }

    /**
     * 把选中文本包装为标准挖空语法（后台编辑器「一键设为挖空」）。
     */
    public static String wrapAsCloze(String selectedText) {
        if (selectedText == null || selectedText.trim().length() == 0) {
            return "";
        }
        return "{{c1::" + selectedText.trim() + "}}";
    }

    /** 检查遮蔽 LaTeX 后是否仍存在不成对的双大括号 */
    private static boolean hasUnclosedBraces(String content) {
        String masked = maskLatex(content);
        StringBuilder rest = new StringBuilder(masked);
        List<ClozeBlank> blanks = parseBlanks(content);
        for (int i = blanks.size() - 1; i >= 0; i--) {
            ClozeBlank blank = blanks.get(i);
            rest.replace(blank.getStart(), blank.getEnd(), "");
        }
        String remain = rest.toString();
        return remain.contains("{{") || remain.contains("}}");
    }

    /**
     * 将 $...$ / $$...$$ 区间等长替换为空格（保留偏移量）。
     */
    private static String maskLatex(String content) {
        char[] chars = content.toCharArray();
        boolean inBlock = false;
        boolean inInline = false;
        int i = 0;
        while (i < chars.length) {
            if (chars[i] == '$' && i + 1 < chars.length && chars[i + 1] == '$') {
                inBlock = !inBlock;
                chars[i] = ' ';
                chars[i + 1] = ' ';
                i += 2;
                continue;
            }
            if (chars[i] == '$' && !inBlock) {
                inInline = !inInline;
                chars[i] = ' ';
                i++;
                continue;
            }
            if (inBlock || inInline) {
                chars[i] = ' ';
            }
            i++;
        }
        return new String(chars);
    }

    private static String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.length() == 0 ? null : trimmed;
    }
}
