package com.card.learn.module.community.service;

import com.card.learn.module.community.model.entity.BizContributionReward;
import com.card.learn.module.content.model.entity.BizKnowledgeEdge;

import java.util.List;
import java.util.Map;

/**
 * 共创纠错与图谱边审核奖励服务（v2.1）
 */
public interface IContributionService {

    List<BizKnowledgeEdge> listPendingEdges();

    Map<String, Object> auditEdge(Long reviewerId, Long edgeId, boolean approved, String reason);

    Map<String, Object> rewardFeedback(Long reviewerId, Long feedbackId);

    Map<String, Object> listMyRewards(Long userId);
}
