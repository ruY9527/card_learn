package com.card.learn.module.community.controller;

import com.card.learn.common.exception.BusinessException;
import com.card.learn.common.model.Result;
import com.card.learn.infrastructure.security.SecurityUtils;
import com.card.learn.module.community.service.IContributionService;
import com.card.learn.module.content.model.entity.BizKnowledgeEdge;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/**
 * 众包纠错与图谱边共创审核激励控制器（v2.1）
 */
@RestController
@RequestMapping("/community/contributions")
@Api(tags = "共创审核与激励")
@RequiredArgsConstructor
public class ContributionController {

    private final IContributionService contributionService;
    private final SecurityUtils securityUtils;

    @GetMapping("/edges/pending")
    @ApiOperation("查询待审核的用户投稿图谱边（管理员）")
    public Result<List<BizKnowledgeEdge>> listPendingEdges() {
        requireAdmin();
        return Result.success(contributionService.listPendingEdges());
    }

    @PostMapping("/edges/{edgeId}/audit")
    @ApiOperation("审核图谱边并发放共创经验奖励（管理员）")
    public Result<Map<String, Object>> auditEdge(
            @PathVariable Long edgeId,
            @RequestBody Map<String, Object> body) {
        requireAdmin();
        boolean approved = body != null && Boolean.TRUE.equals(body.get("approved"));
        String reason = body != null && body.get("reason") != null ? body.get("reason").toString() : null;
        return Result.success(contributionService.auditEdge(
                securityUtils.getCurrentUserId(), edgeId, approved, reason));
    }

    @PostMapping("/feedback/{feedbackId}/reward")
    @ApiOperation("采纳卡片纠错反馈并发放经验奖励（管理员）")
    public Result<Map<String, Object>> rewardFeedback(@PathVariable Long feedbackId) {
        requireAdmin();
        return Result.success(contributionService.rewardFeedback(
                securityUtils.getCurrentUserId(), feedbackId));
    }

    @GetMapping("/my")
    @ApiOperation("查询个人共创奖励记录")
    public Result<Map<String, Object>> listMyRewards() {
        return Result.success(contributionService.listMyRewards(securityUtils.getCurrentUserId()));
    }

    private void requireAdmin() {
        if (!securityUtils.isAdmin()) {
            throw new BusinessException("仅管理员可执行此操作");
        }
    }
}
