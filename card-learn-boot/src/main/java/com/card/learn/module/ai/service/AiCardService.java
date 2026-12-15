package com.card.learn.module.ai.service;

import com.card.learn.module.ai.model.dto.AiCardDTO;
import com.card.learn.module.ai.model.dto.AiConvertV2DTO;
import com.card.learn.module.ai.model.vo.AiUsageStatsVO;

import java.util.List;

/**
 * AI 卡片服务
 */
public interface AiCardService {

    /**
     * 文本转卡片（本地规则解析，保留用于兼容旧接口 /ai/convert）
     */
    List<AiCardDTO> convertText(String content);

    /**
     * 两阶段智能抽卡（/ai/convert/v2）：Pass1 原子考点提纲 + Pass2 结构化闪卡 + 规则质检
     */
    List<AiCardDTO> convertTextV2(AiConvertV2DTO dto);

    /**
     * 批量保存 AI 生成的卡片（默认直接发布，兼容旧调用）
     *
     * @param subjectId 科目ID
     * @param cards     卡片列表
     */
    void batchSaveCards(Long subjectId, List<AiCardDTO> cards);

    /**
     * 批量保存 AI 生成的卡片，支持指定入库模式
     *
     * @param subjectId  科目ID
     * @param cards      卡片列表
     * @param saveTarget PUBLISHED 直接发布 / AUDIT 进入待审批草稿表
     */
    void batchSaveCards(Long subjectId, List<AiCardDTO> cards, String saveTarget);

    /**
     * 获取今日 / 近 7 日 AI Token 消耗概览（管理后台）
     */
    AiUsageStatsVO getUsageStats();
}
