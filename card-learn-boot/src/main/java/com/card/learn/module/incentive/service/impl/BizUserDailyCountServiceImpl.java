package com.card.learn.module.incentive.service.impl;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.card.learn.module.incentive.mapper.BizUserDailyCountMapper;
import com.card.learn.module.incentive.model.entity.BizUserDailyCount;
import com.card.learn.module.incentive.service.IBizUserDailyCountService;
import org.springframework.stereotype.Service;

/**
 * 用户每日计数实体服务实现
 */
@Service
public class BizUserDailyCountServiceImpl extends ServiceImpl<BizUserDailyCountMapper, BizUserDailyCount>
        implements IBizUserDailyCountService {
}
