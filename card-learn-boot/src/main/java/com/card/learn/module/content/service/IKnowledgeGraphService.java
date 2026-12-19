package com.card.learn.module.content.service;

import com.card.learn.module.content.graph.SemanticDuplicateDetector;
import com.card.learn.module.content.model.dto.KnowledgeEdgeSaveDTO;
import com.card.learn.module.content.model.vo.EmbeddingRebuildResultVO;
import com.card.learn.module.content.model.vo.KnowledgeGraphVO;
import com.card.learn.module.content.model.vo.SimilarCardVO;

import java.util.List;

/**
 * 知识图谱与语义检索服务接口（v2.0）
 */
public interface IKnowledgeGraphService {

    KnowledgeGraphVO getCardGraph(Long userId, Long cardId, Integer depth, Integer maxNodes);

    KnowledgeGraphVO getSubjectGraph(Long userId, Long subjectId, Long chapterId, String edgeType, Integer maxNodes);

    KnowledgeGraphVO.GraphEdgeVO addEdge(Long userId, boolean isAdmin, KnowledgeEdgeSaveDTO dto);

    void deleteEdge(Long userId, boolean isAdmin, Long edgeId);

    List<SimilarCardVO> findSimilarCards(Long cardId, Integer topK);

    EmbeddingRebuildResultVO rebuildEmbeddings(Long subjectId);

    List<SemanticDuplicateDetector.CardPairSuggestion> suggestEdges(Long subjectId, Double minSimilarity, Integer limit);
}
