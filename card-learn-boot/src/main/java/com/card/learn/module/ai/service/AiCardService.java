package com.card.learn.module.ai.service;

import com.card.learn.module.ai.model.dto.AiCardDTO;

import java.util.List;

/**
 * AI 卡片服务
 */
public interface AiCardService {

    /**
     * 文本转卡片（当前为本地模拟解析）
     */
    List<AiCardDTO> convertText(String content);

    /**
     * 批量保存 AI 生成的卡片
     *
     * @param subjectId 科目ID
     * @param cards     卡片列表
     */
    void batchSaveCards(Long subjectId, List<AiCardDTO> cards);
}
