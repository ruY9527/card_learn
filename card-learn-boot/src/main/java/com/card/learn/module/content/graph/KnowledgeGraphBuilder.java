package com.card.learn.module.content.graph;

import com.card.learn.module.content.model.entity.BizCard;
import com.card.learn.module.content.model.entity.BizKnowledgeEdge;
import com.card.learn.module.content.model.vo.KnowledgeGraphVO;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 知识图谱 BFS 子图构建器（v2.0，纯 Java 环路安全）
 */
public final class KnowledgeGraphBuilder {

    private KnowledgeGraphBuilder() {
    }

    public static KnowledgeGraphVO buildSubgraph(
            Long centerCardId,
            int maxDepth,
            int maxNodes,
            List<BizKnowledgeEdge> allEdges,
            Map<Long, BizCard> cardMap,
            Map<Long, Integer> masteryMap) {
        int depthLimit = Math.max(1, Math.min(3, maxDepth));
        int nodeLimit = Math.max(5, Math.min(80, maxNodes));

        KnowledgeGraphVO vo = new KnowledgeGraphVO();
        vo.setCenterCardId(centerCardId);

        Map<Long, List<BizKnowledgeEdge>> adjacency = new HashMap<Long, List<BizKnowledgeEdge>>();
        if (allEdges != null) {
            for (BizKnowledgeEdge e : allEdges) {
                adjacency.computeIfAbsent(e.getSourceCardId(), k -> new ArrayList<BizKnowledgeEdge>()).add(e);
                adjacency.computeIfAbsent(e.getTargetCardId(), k -> new ArrayList<BizKnowledgeEdge>()).add(e);
            }
        }

        Map<Long, Integer> depthMap = new HashMap<Long, Integer>();
        Deque<Long> queue = new ArrayDeque<Long>();
        if (centerCardId != null) {
            depthMap.put(centerCardId, 0);
            queue.add(centerCardId);
        }

        while (!queue.isEmpty() && depthMap.size() < nodeLimit) {
            Long current = queue.poll();
            int curDepth = depthMap.get(current);
            if (curDepth >= depthLimit) {
                continue;
            }
            List<BizKnowledgeEdge> incident = adjacency.get(current);
            if (incident == null) {
                continue;
            }
            for (BizKnowledgeEdge edge : incident) {
                Long neighbor = current.equals(edge.getSourceCardId())
                        ? edge.getTargetCardId() : edge.getSourceCardId();
                if (neighbor == null) {
                    continue;
                }
                if (!depthMap.containsKey(neighbor) && depthMap.size() < nodeLimit) {
                    depthMap.put(neighbor, curDepth + 1);
                    queue.add(neighbor);
                }
            }
        }

        // 收集所有端点均在子图内的诱导边（包含同层节点之间的关联边）
        Set<Long> addedEdgeIds = new HashSet<Long>();
        if (allEdges != null) {
            for (BizKnowledgeEdge edge : allEdges) {
                if (depthMap.containsKey(edge.getSourceCardId())
                        && depthMap.containsKey(edge.getTargetCardId())) {
                    Long eid = edge.getEdgeId();
                    if (eid == null || addedEdgeIds.add(eid)) {
                        vo.getEdges().add(toEdgeVO(edge));
                    }
                }
            }
        }

        for (Map.Entry<Long, Integer> entry : depthMap.entrySet()) {
            Long cardId = entry.getKey();
            BizCard card = cardMap == null ? null : cardMap.get(cardId);
            vo.getNodes().add(toNodeVO(cardId, card, masteryMap, entry.getValue()));
        }
        return vo;
    }

    public static KnowledgeGraphVO.GraphNodeVO toNodeVO(
            Long cardId, BizCard card, Map<Long, Integer> masteryMap, int depth) {
        KnowledgeGraphVO.GraphNodeVO node = new KnowledgeGraphVO.GraphNodeVO();
        node.setCardId(cardId);
        node.setDepth(depth);
        if (card != null) {
            node.setSubjectId(card.getSubjectId());
            node.setChapterId(card.getChapterId());
            node.setDifficultyLevel(card.getDifficultyLevel());
            node.setTitle(truncateTitle(card.getFrontContent()));
        } else {
            node.setTitle("卡片 #" + cardId);
        }
        Integer status = masteryMap == null ? null : masteryMap.get(cardId);
        node.setMasteryStatus(status == null ? -1 : status);
        return node;
    }

    public static KnowledgeGraphVO.GraphEdgeVO toEdgeVO(BizKnowledgeEdge e) {
        KnowledgeGraphVO.GraphEdgeVO evo = new KnowledgeGraphVO.GraphEdgeVO();
        evo.setEdgeId(e.getEdgeId());
        evo.setSourceCardId(e.getSourceCardId());
        evo.setTargetCardId(e.getTargetCardId());
        evo.setEdgeType(e.getEdgeType());
        evo.setWeight(e.getWeight());
        evo.setReason(e.getReason());
        evo.setSourceType(e.getSourceType());
        return evo;
    }

    private static String truncateTitle(String front) {
        if (front == null) {
            return "";
        }
        String single = front.replaceAll("[\\r\\n]+", " ").trim();
        return single.length() > 36 ? single.substring(0, 36) + "..." : single;
    }
}
