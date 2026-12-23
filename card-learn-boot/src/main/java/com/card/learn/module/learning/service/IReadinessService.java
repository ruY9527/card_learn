package com.card.learn.module.learning.service;

import com.card.learn.module.learning.algorithm.ExamReadinessCalculator.ReadinessResult;

import java.util.Map;

/**
 * 备考就绪度与阶段战报服务（v2.9）
 */
public interface IReadinessService {

    /** 融合四维指标的备考就绪度指数 */
    ReadinessResult getReadiness(Long userId);

    /** 生成阶段/年度学习战报卡片（30d / 100d / year） */
    Map<String, Object> getMilestoneCard(Long userId, String range);
}
