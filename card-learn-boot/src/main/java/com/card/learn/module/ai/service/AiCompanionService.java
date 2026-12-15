package com.card.learn.module.ai.service;

import com.card.learn.module.ai.model.dto.AiCompareDTO;
import com.card.learn.module.ai.model.dto.AiExplainDTO;
import com.card.learn.module.ai.model.dto.AiFeynmanDTO;
import com.card.learn.module.ai.model.vo.AiCompanionVO;
import com.card.learn.module.ai.model.vo.AiQuotaVO;
import com.card.learn.module.ai.model.vo.FeynmanRecordVO;

import java.util.List;

/**
 * AI 伴学助教服务：深入讲解、易混对比、费曼自测
 */
public interface AiCompanionService {

    /**
     * 深入讲解（带共享缓存，命中不扣配额；仅管理员可 forceRefresh）
     */
    AiCompanionVO explain(AiExplainDTO dto);

    /**
     * 易混对比（带共享缓存，命中不扣配额）
     */
    AiCompanionVO compare(AiCompareDTO dto);

    /**
     * 费曼自测：AI 批改打分并落表，消耗 1 次当日配额
     */
    FeynmanRecordVO feynman(AiFeynmanDTO dto);

    /**
     * 查询当前用户在指定卡片的历史费曼自测记录
     */
    List<FeynmanRecordVO> feynmanHistory(Long cardId, Integer limit);

    /**
     * 当前用户今日 AI 配额与功能开关状态
     */
    AiQuotaVO quota();
}
