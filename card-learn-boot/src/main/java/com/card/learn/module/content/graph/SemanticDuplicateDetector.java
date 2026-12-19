package com.card.learn.module.content.graph;

import com.card.learn.module.content.model.entity.BizCard;
import lombok.Data;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 语义重复卡检测与知识图谱候选边推荐器（v2.2，纯 Java）
 */
public final class SemanticDuplicateDetector {

    private SemanticDuplicateDetector() {
    }

    @Data
    public static class CardPairSuggestion implements Serializable {
        private static final long serialVersionUID = 1L;
        private Long sourceCardId;
        private Long targetCardId;
        private String sourceTitle;
        private String targetTitle;
        private double similarity;
        private String suggestedRelation;
    }

    public static List<CardPairSuggestion> detectPairs(
            List<BizCard> cards, double minSimilarity, int maxResults) {
        List<CardPairSuggestion> results = new ArrayList<CardPairSuggestion>();
        if (cards == null || cards.size() < 2) {
            return results;
        }
        int limit = Math.max(1, Math.min(100, maxResults));
        Map<Long, Map<String, Double>> termCache = new HashMap<Long, Map<String, Double>>();
        for (BizCard c : cards) {
            String text = (c.getFrontContent() == null ? "" : c.getFrontContent()) + " "
                    + (c.getBackContent() == null ? "" : c.getBackContent());
            termCache.put(c.getCardId(), LexicalFallbackEmbedder.extractTerms(text));
        }

        for (int i = 0; i < cards.size(); i++) {
            BizCard a = cards.get(i);
            Map<String, Double> ta = termCache.get(a.getCardId());
            for (int j = i + 1; j < cards.size(); j++) {
                BizCard b = cards.get(j);
                double sim = VectorSimilarityUtil.sparseCosine(ta, termCache.get(b.getCardId()));
                if (sim >= minSimilarity) {
                    CardPairSuggestion pair = new CardPairSuggestion();
                    pair.setSourceCardId(a.getCardId());
                    pair.setTargetCardId(b.getCardId());
                    pair.setSourceTitle(truncate(a.getFrontContent()));
                    pair.setTargetTitle(truncate(b.getFrontContent()));
                    pair.setSimilarity(Math.round(sim * 1000.0) / 1000.0);
                    pair.setSuggestedRelation(sim >= 0.85 ? "DUPLICATE" : (sim >= 0.45 ? "CONFUSABLE" : "RELATED"));
                    results.add(pair);
                }
            }
        }
        results.sort(new Comparator<CardPairSuggestion>() {
            @Override
            public int compare(CardPairSuggestion x, CardPairSuggestion y) {
                return Double.compare(y.getSimilarity(), x.getSimilarity());
            }
        });
        return results.size() > limit ? new ArrayList<CardPairSuggestion>(results.subList(0, limit)) : results;
    }

    private static String truncate(String s) {
        return com.card.learn.common.util.TextFormatUtil.truncateSingleLine(s, 40);
    }
}
