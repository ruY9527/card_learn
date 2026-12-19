package com.card.learn.module.content;

import com.card.learn.module.content.graph.KnowledgeGraphBuilder;
import com.card.learn.module.content.graph.LexicalFallbackEmbedder;
import com.card.learn.module.content.graph.VectorSimilarityUtil;
import com.card.learn.module.content.model.entity.BizCard;
import com.card.learn.module.content.model.entity.BizKnowledgeEdge;
import com.card.learn.module.content.model.vo.KnowledgeGraphVO;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class V2KnowledgeGraphTest {

    @Test
    void cosineAndLexicalEmbedderWorkOffline() {
        assertEquals(1.0, VectorSimilarityUtil.cosine(new double[] { 1.0, 2.0 }, new double[] { 2.0, 4.0 }), 1e-6);
        assertEquals(0.0, VectorSimilarityUtil.cosine(new double[] { 1.0, 0.0 }, new double[] { 0.0, 1.0 }), 1e-6);

        Map<String, Double> a = LexicalFallbackEmbedder.extractTerms("TCP 三次握手与四次挥手 拥塞控制");
        Map<String, Double> b = LexicalFallbackEmbedder.extractTerms("TCP 三次握手 连接建立过程");
        Map<String, Double> c = LexicalFallbackEmbedder.extractTerms("操作系统 进程调度 时间片轮转");

        double simAB = VectorSimilarityUtil.sparseCosine(a, b);
        double simAC = VectorSimilarityUtil.sparseCosine(a, c);
        assertTrue(simAB > simAC);
        assertTrue(simAB > 0.2);
    }

    @Test
    void graphBuilderHandlesCyclesAndDepthLimit() {
        BizKnowledgeEdge e1 = edge(1L, 100L, 200L, "PREREQUISITE");
        BizKnowledgeEdge e2 = edge(2L, 200L, 300L, "CONFUSABLE");
        BizKnowledgeEdge e3 = edge(3L, 300L, 100L, "RELATED");
        BizKnowledgeEdge e4 = edge(4L, 300L, 400L, "RELATED");

        Map<Long, BizCard> cardMap = new HashMap<Long, BizCard>();
        for (long id : new long[] { 100L, 200L, 300L, 400L }) {
            BizCard card = new BizCard();
            card.setCardId(id);
            card.setSubjectId(1L);
            card.setFrontContent("考点 " + id);
            cardMap.put(id, card);
        }

        KnowledgeGraphVO oneHop = KnowledgeGraphBuilder.buildSubgraph(
                100L, 1, 20, Arrays.asList(e1, e2, e3, e4), cardMap, Collections.singletonMap(100L, 2));
        assertEquals(3, oneHop.getNodes().size());
        assertEquals(3, oneHop.getEdges().size());

        KnowledgeGraphVO twoHop = KnowledgeGraphBuilder.buildSubgraph(
                100L, 2, 20, Arrays.asList(e1, e2, e3, e4), cardMap, Collections.<Long, Integer>emptyMap());
        assertEquals(4, twoHop.getNodes().size());
    }

    private static BizKnowledgeEdge edge(Long edgeId, Long src, Long tgt, String type) {
        BizKnowledgeEdge e = new BizKnowledgeEdge();
        e.setEdgeId(edgeId);
        e.setSubjectId(1L);
        e.setSourceCardId(src);
        e.setTargetCardId(tgt);
        e.setEdgeType(type);
        return e;
    }
}
