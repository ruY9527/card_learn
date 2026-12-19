package com.card.learn.module.content.graph;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 离线词法降级向量化器（v2.0）
 *
 * <p>当外部 Embedding API 未启用时，基于英文单词与中文字符 bigram 生成轻量稀疏 TF 权重，
 * 确保语义检索、相似卡片联想与语义去重在零外部依赖环境下可用。</p>
 */
public final class LexicalFallbackEmbedder {

    public static final String MODEL_NAME = "LEXICAL_TFIDF";
    private static final int MAX_TERMS = 48;

    private LexicalFallbackEmbedder() {
    }

    public static Map<String, Double> extractTerms(String text) {
        Map<String, Integer> freq = new HashMap<String, Integer>();
        if (text == null || text.trim().isEmpty()) {
            return new LinkedHashMap<String, Double>();
        }
        String lower = text.toLowerCase();
        StringBuilder latin = new StringBuilder();
        StringBuilder cjk = new StringBuilder();

        for (int i = 0; i < lower.length(); i++) {
            char ch = lower.charAt(i);
            if ((ch >= 'a' && ch <= 'z') || (ch >= '0' && ch <= '9')) {
                flushCjk(cjk, freq);
                latin.append(ch);
            } else if (isCjk(ch)) {
                flushLatin(latin, freq);
                cjk.append(ch);
            } else {
                flushLatin(latin, freq);
                flushCjk(cjk, freq);
            }
        }
        flushLatin(latin, freq);
        flushCjk(cjk, freq);

        List<Map.Entry<String, Integer>> entries = new ArrayList<Map.Entry<String, Integer>>(freq.entrySet());
        entries.sort(new Comparator<Map.Entry<String, Integer>>() {
            @Override
            public int compare(Map.Entry<String, Integer> a, Map.Entry<String, Integer> b) {
                int cmp = Integer.compare(b.getValue(), a.getValue());
                return cmp != 0 ? cmp : a.getKey().compareTo(b.getKey());
            }
        });

        Map<String, Double> weights = new LinkedHashMap<String, Double>();
        int limit = Math.min(MAX_TERMS, entries.size());
        for (int i = 0; i < limit; i++) {
            Map.Entry<String, Integer> e = entries.get(i);
            weights.put(e.getKey(), Math.round((1.0 + Math.log(e.getValue())) * 1000.0) / 1000.0);
        }
        return weights;
    }

    private static void flushLatin(StringBuilder sb, Map<String, Integer> freq) {
        if (sb.length() >= 2) {
            String token = sb.toString();
            freq.put(token, freq.containsKey(token) ? freq.get(token) + 1 : 1);
        }
        sb.setLength(0);
    }

    private static void flushCjk(StringBuilder sb, Map<String, Integer> freq) {
        int len = sb.length();
        if (len == 1) {
            String token = sb.toString();
            freq.put(token, freq.containsKey(token) ? freq.get(token) + 1 : 1);
        } else if (len >= 2) {
            for (int i = 0; i < len - 1; i++) {
                String bigram = sb.substring(i, i + 2);
                freq.put(bigram, freq.containsKey(bigram) ? freq.get(bigram) + 1 : 1);
            }
        }
        sb.setLength(0);
    }

    private static boolean isCjk(char ch) {
        return ch >= '\u4E00' && ch <= '\u9FFF';
    }
}
