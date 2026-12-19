package com.card.learn.module.community.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.card.learn.common.constant.ContributionType;
import com.card.learn.common.exception.BusinessException;
import com.card.learn.module.community.mapper.BizContributionRewardMapper;
import com.card.learn.module.community.mapper.BizFeedbackMapper;
import com.card.learn.module.community.model.entity.BizContributionReward;
import com.card.learn.module.community.model.entity.BizFeedback;
import com.card.learn.module.community.service.IContributionService;
import com.card.learn.module.content.mapper.BizKnowledgeEdgeMapper;
import com.card.learn.module.content.model.entity.BizKnowledgeEdge;
import com.card.learn.module.incentive.service.ExpLevelService;
import com.card.learn.module.system.service.ISysConfigService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 共创纠错与图谱边审核激励服务实现（v2.1，严格幂等）
 */
@Service
@RequiredArgsConstructor
public class ContributionServiceImpl implements IContributionService {

    public static final String KEY_CONTRIBUTION_EXP = "incentive.exp.contribution_approved";
    private static final int DEFAULT_CONTRIBUTION_EXP = 30;

    private final BizKnowledgeEdgeMapper edgeMapper;
    private final BizFeedbackMapper feedbackMapper;
    private final BizContributionRewardMapper rewardMapper;
    private final ExpLevelService expLevelService;
    private final ISysConfigService sysConfigService;

    @Override
    public List<BizKnowledgeEdge> listPendingEdges() {
        return edgeMapper.selectList(
                new LambdaQueryWrapper<BizKnowledgeEdge>()
                        .eq(BizKnowledgeEdge::getAuditStatus, "PENDING")
                        .orderByAsc(BizKnowledgeEdge::getCreateTime));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> auditEdge(Long reviewerId, Long edgeId, boolean approved, String reason) {
        BizKnowledgeEdge edge = edgeMapper.selectById(edgeId);
        if (edge == null) {
            throw new BusinessException("待审核图谱关联边不存在");
        }
        edge.setAuditStatus(approved ? "APPROVED" : "REJECTED");
        if (reason != null && !reason.trim().isEmpty()) {
            edge.setReason(reason.trim());
        }
        edgeMapper.updateById(edge);

        int awarded = 0;
        if (approved && edge.getCreateBy() != null) {
            awarded = awardIdempotent(
                    edge.getCreateBy(), ContributionType.GRAPH_EDGE, edgeId, reviewerId, "知识图谱关联审核通过奖励");
        }
        Map<String, Object> resp = new HashMap<String, Object>();
        resp.put("edgeId", edgeId);
        resp.put("auditStatus", edge.getAuditStatus());
        resp.put("expAwarded", awarded);
        return resp;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> rewardFeedback(Long reviewerId, Long feedbackId) {
        BizFeedback feedback = feedbackMapper.selectById(feedbackId);
        if (feedback == null) {
            throw new BusinessException("反馈记录不存在");
        }
        if (feedback.getUserId() == null) {
            throw new BusinessException("反馈缺少提交用户");
        }
        feedback.setStatus("1");
        feedbackMapper.updateById(feedback);
        int awarded = awardIdempotent(
                feedback.getUserId(), ContributionType.CARD_CORRECTION, feedbackId, reviewerId, "卡片纠错被采纳奖励");
        Map<String, Object> resp = new HashMap<String, Object>();
        resp.put("feedbackId", feedbackId);
        resp.put("expAwarded", awarded);
        return resp;
    }

    @Override
    public Map<String, Object> listMyRewards(Long userId) {
        if (userId == null) {
            throw new BusinessException("请先登录");
        }
        List<BizContributionReward> records = rewardMapper.selectList(
                new LambdaQueryWrapper<BizContributionReward>()
                        .eq(BizContributionReward::getUserId, userId)
                        .orderByDesc(BizContributionReward::getCreateTime));
        int totalExp = 0;
        for (BizContributionReward r : records) {
            totalExp += r.getExpAwarded() == null ? 0 : r.getExpAwarded();
        }
        Map<String, Object> resp = new HashMap<String, Object>();
        resp.put("totalExpAwarded", totalExp);
        resp.put("count", records.size());
        resp.put("records", records);
        return resp;
    }

    private int awardIdempotent(
            Long contributorId, ContributionType type, Long refId, Long reviewerId, String desc) {
        BizContributionReward existing = rewardMapper.selectOne(
                new LambdaQueryWrapper<BizContributionReward>()
                        .eq(BizContributionReward::getContributionType, type.getCode())
                        .eq(BizContributionReward::getRefId, refId));
        if (existing != null) {
            return 0;
        }
        int exp = resolveContributionExp();
        BizContributionReward reward = new BizContributionReward();
        reward.setUserId(contributorId);
        reward.setContributionType(type.getCode());
        reward.setRefId(refId);
        reward.setExpAwarded(exp);
        reward.setReviewerId(reviewerId);
        reward.setCreateTime(LocalDateTime.now());
        rewardMapper.insert(reward);
        expLevelService.awardExpOnce(contributorId, exp, type.getCode(), String.valueOf(refId), desc);
        return exp;
    }

    private int resolveContributionExp() {
        String raw = sysConfigService.getConfigValue(KEY_CONTRIBUTION_EXP);
        if (raw == null || raw.trim().isEmpty()) {
            return DEFAULT_CONTRIBUTION_EXP;
        }
        try {
            return Math.max(5, Math.min(200, Integer.parseInt(raw.trim())));
        } catch (NumberFormatException ignored) {
            return DEFAULT_CONTRIBUTION_EXP;
        }
    }
}
