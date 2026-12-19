package com.card.learn.module.content.controller;

import com.card.learn.common.model.Result;
import com.card.learn.infrastructure.security.SecurityUtils;
import com.card.learn.module.content.graph.SemanticDuplicateDetector;
import com.card.learn.module.content.model.dto.KnowledgeEdgeSaveDTO;
import com.card.learn.module.content.model.vo.EmbeddingRebuildResultVO;
import com.card.learn.module.content.model.vo.KnowledgeGraphVO;
import com.card.learn.module.content.model.vo.SimilarCardVO;
import com.card.learn.module.content.service.IKnowledgeGraphService;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 知识图谱与语义向量检索控制器（v2.0）
 */
@RestController
@RequestMapping("/content/graph")
@Api(tags = "知识图谱与语义检索")
@RequiredArgsConstructor
public class KnowledgeGraphController {

    private final IKnowledgeGraphService knowledgeGraphService;
    private final SecurityUtils securityUtils;

    @GetMapping("/card/{cardId}")
    @ApiOperation("获取单卡 1-2 跳关联知识图谱")
    public Result<KnowledgeGraphVO> getCardGraph(
            @PathVariable Long cardId,
            @RequestParam(value = "depth", defaultValue = "2") Integer depth,
            @RequestParam(value = "maxNodes", defaultValue = "30") Integer maxNodes) {
        return Result.success(knowledgeGraphService.getCardGraph(
                securityUtils.getCurrentUserId(), cardId, depth, maxNodes));
    }

    @GetMapping("/subject/{subjectId}")
    @ApiOperation("获取科目级知识图谱")
    public Result<KnowledgeGraphVO> getSubjectGraph(
            @PathVariable Long subjectId,
            @RequestParam(value = "chapterId", required = false) Long chapterId,
            @RequestParam(value = "edgeType", required = false) String edgeType,
            @RequestParam(value = "maxNodes", defaultValue = "50") Integer maxNodes) {
        return Result.success(knowledgeGraphService.getSubjectGraph(
                securityUtils.getCurrentUserId(), subjectId, chapterId, edgeType, maxNodes));
    }

    @PostMapping("/edges")
    @ApiOperation("新增知识关联边")
    public Result<KnowledgeGraphVO.GraphEdgeVO> addEdge(@RequestBody KnowledgeEdgeSaveDTO dto) {
        Long userId = securityUtils.getCurrentUserId();
        return Result.success(knowledgeGraphService.addEdge(userId, securityUtils.isAdmin(), dto));
    }

    @DeleteMapping("/edges/{edgeId}")
    @ApiOperation("删除知识关联边")
    public Result<Void> deleteEdge(@PathVariable Long edgeId) {
        Long userId = securityUtils.getCurrentUserId();
        knowledgeGraphService.deleteEdge(userId, securityUtils.isAdmin(), edgeId);
        return Result.success();
    }

    @GetMapping("/similar/{cardId}")
    @ApiOperation("获取语义相似 Top-K 卡片")
    public Result<List<SimilarCardVO>> findSimilarCards(
            @PathVariable Long cardId,
            @RequestParam(value = "topK", defaultValue = "5") Integer topK) {
        return Result.success(knowledgeGraphService.findSimilarCards(cardId, topK));
    }

    @GetMapping("/suggest-edges/{subjectId}")
    @ApiOperation("语义推荐潜在关联边或重复卡片对")
    public Result<List<SemanticDuplicateDetector.CardPairSuggestion>> suggestEdges(
            @PathVariable Long subjectId,
            @RequestParam(value = "minSimilarity", defaultValue = "0.35") Double minSimilarity,
            @RequestParam(value = "limit", defaultValue = "20") Integer limit) {
        return Result.success(knowledgeGraphService.suggestEdges(subjectId, minSimilarity, limit));
    }

    @PostMapping("/embeddings/rebuild")
    @ApiOperation("增量重建卡片语义向量与词法索引")
    public Result<EmbeddingRebuildResultVO> rebuildEmbeddings(
            @RequestParam(value = "subjectId", required = false) Long subjectId) {
        return Result.success(knowledgeGraphService.rebuildEmbeddings(subjectId));
    }
}
