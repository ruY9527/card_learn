package com.card.learn.module.content.graph;

import java.util.Map;

/**
 * 纯 Java 向量与稀疏词频余弦相似度工具（v2.0，JDK 8 兼容）
 */
public final class VectorSimilarityUtil {

    private VectorSimilarityUtil() {
    }

    /** 稠密向量余弦相似度（范围 [0, 1] 钳位） */
    public static double cosine(double[] a, double[] b) {
        if (a == null || b == null || a.length == 0 || a.length != b.length) {
            return 0.0;
        }
        double dot = 0.0;
        double normA = 0.0;
        double normB = 0.0;
        for (int i = 0; i < a.length; i++) {
            dot += a[i] * b[i];
            normA += a[i] * a[i];
            normB += b[i] * b[i];
        }
        if (normA <= 1e-12 || normB <= 1e-12) {
            return 0.0;
        }
        double value = dot / (Math.sqrt(normA) * Math.sqrt(normB));
        return Math.max(0.0, Math.min(1.0, value));
    }

    /** 稀疏词频权重 Map 余弦相似度 */
    public static double sparseCosine(Map<String, Double> a, Map<String, Double> b) {
        if (a == null || b == null || a.isEmpty() || b.isEmpty()) {
            return 0.0;
        }
        Map<String, Double> smaller = a.size() <= b.size() ? a : b;
        Map<String, Double> larger = a.size() <= b.size() ? b : a;
        double dot = 0.0;
        for (Map.Entry<String, Double> entry : smaller.entrySet()) {
            Double other = larger.get(entry.getKey());
            if (other != null) {
                dot += entry.getValue() * other;
            }
        }
        if (dot <= 1e-12) {
            return 0.0;
        }
        double normA = norm(a);
        double normB = norm(b);
        if (normA <= 1e-12 || normB <= 1e-12) {
            return 0.0;
        }
        double value = dot / (normA * normB);
        return Math.max(0.0, Math.min(1.0, value));
    }

    private static double norm(Map<String, Double> map) {
        double sum = 0.0;
        for (Double v : map.values()) {
            if (v != null) {
                sum += v * v;
            }
        }
        return Math.sqrt(sum);
    }
}
