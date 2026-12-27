package com.card.learn.module.ai.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.card.learn.module.ai.model.entity.BizAiUsageLog;

/**
 * AI 用量日志实体服务（供跨模块只读访问，避免直接注入 Mapper）
 */
public interface IBizAiUsageLogService extends IService<BizAiUsageLog> {
}
