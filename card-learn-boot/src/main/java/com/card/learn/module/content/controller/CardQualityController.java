package com.card.learn.module.content.controller;

import com.card.learn.common.model.PageResultVO;
import com.card.learn.common.model.Result;
import com.card.learn.module.content.graph.SemanticDuplicateDetector;
import com.card.learn.module.content.model.dto.MergeDuplicateCardsDTO;
import com.card.learn.module.content.model.vo.CardQualityIssueVO;
import com.card.learn.module.content.model.vo.CardQualityReportVO;
import com.card.learn.module.content.service.ICardQualityService;
import com.card.learn.module.content.service.IKnowledgeGraphService;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 存量题库健康度巡检控制器（v1.7，管理员权限）
 */
@RestController
@RequestMapping("/content/quality")
@Api(tags = "题库健康度巡检")
@RequiredArgsConstructor
public class CardQualityController {

    private final ICardQualityService cardQualityService;
    private final IKnowledgeGraphService knowledgeGraphService;

    @GetMapping("/semantic-duplicates")
    @ApiOperation("扫描同科目语义高相似度疑似重复卡片对")
    public Result<java.util.List<SemanticDuplicateDetector.CardPairSuggestion>> findSemanticDuplicates(
            @RequestParam("subjectId") Long subjectId,
            @RequestParam(value = "minSimilarity", defaultValue = "0.85") Double minSimilarity,
            @RequestParam(value = "limit", defaultValue = "30") Integer limit) {
        return Result.success(knowledgeGraphService.suggestEdges(subjectId, minSimilarity, limit));
    }

    @GetMapping("/report")
    @ApiOperation("获取题库健康度评分与问题分布报告")
    public Result<CardQualityReportVO> getReport(
            @RequestParam(value = "subjectId", required = false) Long subjectId) {
        return Result.success(cardQualityService.getHealthReport(subjectId));
    }

    @GetMapping("/issues")
    @ApiOperation("分页查询健康度问题卡片")
    public Result<PageResultVO<CardQualityIssueVO>> pageIssues(
            @RequestParam(value = "subjectId", required = false) Long subjectId,
            @RequestParam(value = "issueType", required = false) String issueType,
            @RequestParam(value = "pageNum", defaultValue = "1") int pageNum,
            @RequestParam(value = "pageSize", defaultValue = "20") int pageSize) {
        return Result.success(cardQualityService.pageIssues(subjectId, issueType, pageNum, pageSize));
    }

    @PostMapping("/merge-duplicates")
    @ApiOperation("合并重复卡片并逻辑删除冗余卡")
    public Result<Integer> mergeDuplicates(@RequestBody MergeDuplicateCardsDTO dto) {
        return Result.success(cardQualityService.mergeDuplicates(dto));
    }

    @PostMapping("/check-links")
    @ApiOperation("批量探测扩展资料外链连通性并刷新失效标记")
    public Result<java.util.Map<String, Object>> checkResourceLinks(
            @RequestParam(value = "subjectId", required = false) Long subjectId,
            @RequestParam(value = "maxCheck", defaultValue = "100") Integer maxCheck) {
        return Result.success(cardQualityService.checkResourceLinks(subjectId, maxCheck));
    }
}
