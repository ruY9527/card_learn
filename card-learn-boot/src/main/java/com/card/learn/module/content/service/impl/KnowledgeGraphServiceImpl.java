package com.card.learn.module.content.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.card.learn.common.constant.CardAuditStatus;
import com.card.learn.common.constant.EmbeddingStatus;
import com.card.learn.common.constant.KnowledgeEdgeType;
import com.card.learn.common.exception.BusinessException;
import com.card.learn.module.ai.support.ContentHashUtil;
import com.card.learn.module.content.graph.KnowledgeGraphBuilder;
import com.card.learn.module.content.graph.LexicalFallbackEmbedder;
import com.card.learn.module.content.graph.SemanticDuplicateDetector;
import com.card.learn.module.content.graph.VectorSimilarityUtil;
import com.card.learn.module.content.mapper.BizCardEmbeddingMapper;
import com.card.learn.module.content.mapper.BizCardMapper;
import com.card.learn.module.content.mapper.BizKnowledgeEdgeMapper;
import com.card.learn.module.content.model.dto.KnowledgeEdgeSaveDTO;
import com.card.learn.module.content.model.entity.BizCard;
import com.card.learn.module.content.model.entity.BizCardEmbedding;
import com.card.learn.module.content.model.entity.BizKnowledgeEdge;
import com.card.learn.module.content.model.vo.EmbeddingRebuildResultVO;
import com.card.learn.module.content.model.vo.KnowledgeGraphVO;
import com.card.learn.module.content.model.vo.SimilarCardVO;
import com.card.learn.module.content.service.IKnowledgeGraphService;
import com.card.learn.module.learning.model.entity.BizUserProgress;
import com.card.learn.module.learning.service.IBizUserProgressService;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 知识图谱与语义向量检索服务实现（v2.0）
 */
@Service
@RequiredArgsConstructor
public class KnowledgeGraphServiceImpl implements IKnowledgeGraphService {

    private final BizKnowledgeEdgeMapper edgeMapper;
    private final BizCardEmbeddingMapper embeddingMapper;
    private final BizCardMapper cardMapper;
    private final IBizUserProgressService progressService;
    private final ObjectMapper objectMapper;

    @Override
    public KnowledgeGraphVO getCardGraph(Long userId, Long cardId, Integer depth, Integer maxNodes) {
        BizCard center = cardMapper.selectById(cardId);
        if (center == null) {
            throw new BusinessException("卡片不存在");
        }
        List<BizKnowledgeEdge> edges = edgeMapper.selectList(
                new LambdaQueryWrapper<BizKnowledgeEdge>()
                        .eq(BizKnowledgeEdge::getSubjectId, center.getSubjectId())
                        .eq(BizKnowledgeEdge::getAuditStatus, "APPROVED"));
        Map<Long, BizCard> cardMap = loadCardMap(center.getSubjectId());
        Map<Long, Integer> masteryMap = loadMasteryMap(userId, cardMap.keySet());
        KnowledgeGraphVO vo = KnowledgeGraphBuilder.buildSubgraph(
                cardId, depth == null ? 2 : depth, maxNodes == null ? 30 : maxNodes,
                edges, cardMap, masteryMap);
        vo.setSubjectId(center.getSubjectId());
        return vo;
    }

    @Override
    public KnowledgeGraphVO getSubjectGraph(Long userId, Long subjectId, Long chapterId, String edgeType, Integer maxNodes) {
        int limit = maxNodes == null ? 50 : Math.max(10, Math.min(100, maxNodes));
        LambdaQueryWrapper<BizKnowledgeEdge> eqw = new LambdaQueryWrapper<BizKnowledgeEdge>()
                .eq(BizKnowledgeEdge::getSubjectId, subjectId)
                .eq(BizKnowledgeEdge::getAuditStatus, "APPROVED");
        if (edgeType != null && !edgeType.trim().isEmpty()) {
            eqw.eq(BizKnowledgeEdge::getEdgeType, KnowledgeEdgeType.fromCode(edgeType).getCode());
        }
        List<BizKnowledgeEdge> allEdges = edgeMapper.selectList(eqw);
        Map<Long, BizCard> cardMap = loadCardMap(subjectId);
        Map<Long, Integer> masteryMap = loadMasteryMap(userId, cardMap.keySet());

        KnowledgeGraphVO vo = new KnowledgeGraphVO();
        vo.setSubjectId(subjectId);
        Set<Long> nodeIds = new HashSet<Long>();
        for (BizCard c : cardMap.values()) {
            if (chapterId != null && !chapterId.equals(c.getChapterId())) {
                continue;
            }
            if (nodeIds.size() < limit) {
                nodeIds.add(c.getCardId());
                vo.getNodes().add(KnowledgeGraphBuilder.toNodeVO(c.getCardId(), c, masteryMap, 0));
            }
        }
        for (BizKnowledgeEdge e : allEdges) {
            if (nodeIds.contains(e.getSourceCardId()) && nodeIds.contains(e.getTargetCardId())) {
                vo.getEdges().add(KnowledgeGraphBuilder.toEdgeVO(e));
            }
        }
        return vo;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public KnowledgeGraphVO.GraphEdgeVO addEdge(Long userId, boolean isAdmin, KnowledgeEdgeSaveDTO dto) {
        if (userId == null) {
            throw new BusinessException("请先登录");
        }
        if (dto == null || dto.getSourceCardId() == null || dto.getTargetCardId() == null) {
            throw new BusinessException("起点和终点卡片不能为空");
        }
        if (dto.getSourceCardId().equals(dto.getTargetCardId())) {
            throw new BusinessException("不能将卡片关联到自身");
        }
        BizCard src = cardMapper.selectById(dto.getSourceCardId());
        if (src == null) {
            throw new BusinessException("起点卡片不存在");
        }
        BizKnowledgeEdge edge = new BizKnowledgeEdge();
        edge.setSubjectId(dto.getSubjectId() == null ? src.getSubjectId() : dto.getSubjectId());
        edge.setSourceCardId(dto.getSourceCardId());
        edge.setTargetCardId(dto.getTargetCardId());
        edge.setEdgeType(KnowledgeEdgeType.fromCode(dto.getEdgeType()).getCode());
        edge.setWeight(dto.getWeight() == null ? new BigDecimal("0.800") : dto.getWeight());
        edge.setReason(dto.getReason());
        edge.setSourceType("MANUAL");
        edge.setAuditStatus(isAdmin ? "APPROVED" : "PENDING");
        edge.setCreateBy(userId);
        edgeMapper.insert(edge);
        return KnowledgeGraphBuilder.toEdgeVO(edge);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteEdge(Long userId, boolean isAdmin, Long edgeId) {
        if (userId == null) {
            throw new BusinessException("请先登录");
        }
        BizKnowledgeEdge edge = edgeMapper.selectById(edgeId);
        if (edge == null) {
            throw new BusinessException("关联边不存在");
        }
        if (!isAdmin && !userId.equals(edge.getCreateBy())) {
            throw new BusinessException("无权删除该关联边");
        }
        edgeMapper.deleteById(edgeId);
    }

    @Override
    public List<SimilarCardVO> findSimilarCards(Long cardId, Integer topK) {
        int limit = topK == null ? 5 : Math.max(1, Math.min(20, topK));
        BizCard target = cardMapper.selectById(cardId);
        if (target == null) {
            throw new BusinessException("卡片不存在");
        }
        Map<String, Double> targetTerms = extractTermsForCard(target);
        Map<Long, BizCard> cardMap = loadCardMap(target.getSubjectId());
        List<SimilarCardVO> candidates = new ArrayList<SimilarCardVO>();

        for (BizCard other : cardMap.values()) {
            if (cardId.equals(other.getCardId())) {
                continue;
            }
            Map<String, Double> otherTerms = extractTermsForCard(other);
            double sim = VectorSimilarityUtil.sparseCosine(targetTerms, otherTerms);
            if (sim >= 0.08) {
                SimilarCardVO vo = new SimilarCardVO();
                vo.setCardId(other.getCardId());
                vo.setSubjectId(other.getSubjectId());
                vo.setChapterId(other.getChapterId());
                vo.setFrontContent(other.getFrontContent());
                vo.setSimilarity(Math.round(sim * 1000.0) / 1000.0);
                vo.setSource(LexicalFallbackEmbedder.MODEL_NAME);
                candidates.add(vo);
            }
        }
        candidates.sort(new Comparator<SimilarCardVO>() {
            @Override
            public int compare(SimilarCardVO a, SimilarCardVO b) {
                return Double.compare(b.getSimilarity(), a.getSimilarity());
            }
        });
        return candidates.size() > limit ? new ArrayList<SimilarCardVO>(candidates.subList(0, limit)) : candidates;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public EmbeddingRebuildResultVO rebuildEmbeddings(Long subjectId) {
        LambdaQueryWrapper<BizCard> qw = new LambdaQueryWrapper<BizCard>()
                .eq(BizCard::getAuditStatus, CardAuditStatus.APPROVED.getCode());
        if (subjectId != null) {
            qw.eq(BizCard::getSubjectId, subjectId);
        }
        List<BizCard> cards = cardMapper.selectList(qw);
        int updated = 0;
        int skipped = 0;
        for (BizCard c : cards) {
            String text = (c.getFrontContent() == null ? "" : c.getFrontContent()) + "\n"
                    + (c.getBackContent() == null ? "" : c.getBackContent());
            String hash = ContentHashUtil.sha256(text);
            BizCardEmbedding existing = embeddingMapper.selectById(c.getCardId());
            if (existing != null && hash.equals(existing.getContentHash())
                    && EmbeddingStatus.READY.getCode().equals(existing.getStatus())) {
                skipped++;
                continue;
            }
            Map<String, Double> terms = LexicalFallbackEmbedder.extractTerms(text);
            BizCardEmbedding emb = existing == null ? new BizCardEmbedding() : existing;
            emb.setCardId(c.getCardId());
            emb.setSubjectId(c.getSubjectId());
            emb.setContentHash(hash);
            emb.setModelName(LexicalFallbackEmbedder.MODEL_NAME);
            emb.setDimensions(terms.size());
            emb.setStatus(EmbeddingStatus.READY.getCode());
            emb.setUpdateTime(LocalDateTime.now());
            try {
                emb.setKeywordsJson(objectMapper.writeValueAsString(terms));
            } catch (Exception ignored) {
                emb.setKeywordsJson("{}");
            }
            if (existing == null) {
                embeddingMapper.insert(emb);
            } else {
                embeddingMapper.updateById(emb);
            }
            updated++;
        }
        EmbeddingRebuildResultVO res = new EmbeddingRebuildResultVO();
        res.setTotalScanned(cards.size());
        res.setUpdatedCount(updated);
        res.setSkippedUnchanged(skipped);
        res.setModelName(LexicalFallbackEmbedder.MODEL_NAME);
        return res;
    }

    @Override
    public List<SemanticDuplicateDetector.CardPairSuggestion> suggestEdges(
            Long subjectId, Double minSimilarity, Integer limit) {
        double threshold = minSimilarity == null ? 0.35 : Math.max(0.10, Math.min(0.99, minSimilarity));
        int max = limit == null ? 20 : Math.max(1, Math.min(100, limit));
        List<BizCard> cards = cardMapper.selectList(
                new LambdaQueryWrapper<BizCard>()
                        .eq(BizCard::getSubjectId, subjectId)
                        .eq(BizCard::getAuditStatus, CardAuditStatus.APPROVED.getCode()));
        return SemanticDuplicateDetector.detectPairs(cards, threshold, max);
    }

    private Map<String, Double> extractTermsForCard(BizCard card) {
        BizCardEmbedding cached = embeddingMapper.selectById(card.getCardId());
        if (cached != null && cached.getKeywordsJson() != null && !cached.getKeywordsJson().isEmpty()) {
            try {
                return objectMapper.readValue(cached.getKeywordsJson(),
                        new TypeReference<Map<String, Double>>() {
                        });
            } catch (Exception ignored) {
                // fallback to on-the-fly extraction
            }
        }
        String text = (card.getFrontContent() == null ? "" : card.getFrontContent()) + "\n"
                + (card.getBackContent() == null ? "" : card.getBackContent());
        return LexicalFallbackEmbedder.extractTerms(text);
    }

    private Map<Long, BizCard> loadCardMap(Long subjectId) {
        List<BizCard> cards = cardMapper.selectList(
                new LambdaQueryWrapper<BizCard>()
                        .eq(BizCard::getSubjectId, subjectId)
                        .eq(BizCard::getAuditStatus, CardAuditStatus.APPROVED.getCode()));
        Map<Long, BizCard> map = new HashMap<Long, BizCard>();
        for (BizCard c : cards) {
            map.put(c.getCardId(), c);
        }
        return map;
    }

    private Map<Long, Integer> loadMasteryMap(Long userId, Set<Long> cardIds) {
        if (userId == null || cardIds == null || cardIds.isEmpty()) {
            return Collections.emptyMap();
        }
        List<BizUserProgress> list = progressService.list(
                new LambdaQueryWrapper<BizUserProgress>()
                        .eq(BizUserProgress::getUserId, userId)
                        .in(BizUserProgress::getCardId, cardIds));
        Map<Long, Integer> map = new HashMap<Long, Integer>();
        for (BizUserProgress p : list) {
            map.put(p.getCardId(), p.getStatus());
        }
        return map;
    }
}
