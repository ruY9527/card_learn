package com.card.learn.module.ai.service.impl;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.card.learn.module.ai.mapper.BizAiUsageLogMapper;
import com.card.learn.module.ai.model.entity.BizAiUsageLog;
import com.card.learn.module.ai.service.IBizAiUsageLogService;
import org.springframework.stereotype.Service;

/**
 * AI 用量日志实体服务实现
 */
@Service
public class BizAiUsageLogServiceImpl extends ServiceImpl<BizAiUsageLogMapper, BizAiUsageLog>
        implements IBizAiUsageLogService {
}
