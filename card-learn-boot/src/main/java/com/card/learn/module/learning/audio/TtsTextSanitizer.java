package com.card.learn.module.learning.audio;

import java.util.regex.Pattern;

/**
 * TTS 听背文本清洗器（v2.2）：剥离 Markdown / Cloze / LaTeX 符号，输出自然可朗读文本
 */
public final class TtsTextSanitizer {

    private static final Pattern CODE_BLOCK = Pattern.compile("```[\\s\\S]*?```");
    private static final Pattern INLINE_CODE = Pattern.compile("`([^`]+)`");
    private static final Pattern CLOZE_HINT = Pattern.compile("\\{\\{c\\d+::([^:}]+)(?:::[^}]*)?\\}\\}");
    private static final Pattern CLOZE_SIMPLE = Pattern.compile("\\{\\{([^}]+)\\}\\}");
    private static final Pattern MD_SYNTAX = Pattern.compile("[#>*_~]+");
    private static final Pattern LATEX_DOLLAR = Pattern.compile("\\$+");
    private static final Pattern MULTI_SPACE = Pattern.compile("\\s+");

    private TtsTextSanitizer() {
    }

    public static String toSpeechText(String raw) {
        if (raw == null || raw.trim().isEmpty()) {
            return "";
        }
        String text = raw;
        text = CODE_BLOCK.matcher(text).replaceAll("（代码示例略）");
        text = INLINE_CODE.matcher(text).replaceAll("$1");
        text = CLOZE_HINT.matcher(text).replaceAll("$1");
        text = CLOZE_SIMPLE.matcher(text).replaceAll("$1");
        text = MD_SYNTAX.matcher(text).replaceAll(" ");
        text = LATEX_DOLLAR.matcher(text).replaceAll(" ");
        text = MULTI_SPACE.matcher(text).replaceAll(" ").trim();
        return text;
    }

    /** 根据正面文本长度估算合理的思考停顿秒数（3–10 秒） */
    public static int suggestPauseSeconds(String frontSpeech) {
        int len = frontSpeech == null ? 0 : frontSpeech.length();
        if (len <= 15) {
            return 3;
        }
        if (len <= 40) {
            return 5;
        }
        if (len <= 80) {
            return 7;
        }
        return 10;
    }
}
