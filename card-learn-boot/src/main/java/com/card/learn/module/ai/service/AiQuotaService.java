package com.card.learn.module.ai.service;

import com.card.learn.module.ai.model.dto.AiUsageRecordDTO;
import com.card.learn.module.ai.model.vo.AiQuotaVO;

/**
 * AI 每日配额与调用审计服务
 */
public interface AiQuotaService {

    /**
     * 原子校验并占用 1 次当日配额。
     * 每日配额 <= 0 表示不限制。
     *
     * @param userId 用户ID
     * @return true 占用成功；false 配额已用完
     */
    boolean tryConsume(Long userId);

    /**
     * 归还 1 次当日配额（调用失败时回滚）
     */
    void refund(Long userId);

    /**
     * 今日已用次数
     */
    int getUsedToday(Long userId);

    /**
     * 当前用户今日配额与开关信息
     */
    AiQuotaVO getQuotaInfo(Long userId);

    /**
     * 写入 AI 调用审计日志（不抛出异常，避免影响主流程）
     */
    void recordUsage(AiUsageRecordDTO record);
}
