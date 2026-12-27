package com.card.learn.module.incentive.service.impl;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.card.learn.module.incentive.mapper.BizExpLogMapper;
import com.card.learn.module.incentive.model.entity.BizExpLog;
import com.card.learn.module.incentive.service.IBizExpLogService;
import org.springframework.stereotype.Service;

/**
 * 经验流水实体服务实现
 */
@Service
public class BizExpLogServiceImpl extends ServiceImpl<BizExpLogMapper, BizExpLog>
        implements IBizExpLogService {
}
