package com.card.learn.module.ai.service;

import com.card.learn.module.ai.model.dto.AiCardOptimizeDTO;
import com.card.learn.module.ai.model.dto.AiUrlConvertDTO;
import com.card.learn.module.ai.model.vo.AiCardOptimizeVO;
import com.card.learn.module.ai.model.vo.AiUrlConvertVO;

/**
 * AI 结合文章/视频扩展资料抽卡与优化服务接口（v6.7）
 */
public interface AiCardOptimizeService {

    /**
     * 输入文章/视频 URL（可选补充字幕或笔记）直接智能抽卡，并自动附带溯源资料
     */
    AiUrlConvertVO convertFromUrl(AiUrlConvertDTO dto);

    /**
     * 结合卡片已挂载资料及临时粘贴的外链，对卡片进行 AI 润色、补全与子卡拆分建议
     */
    AiCardOptimizeVO optimizeCard(AiCardOptimizeDTO dto);
}
