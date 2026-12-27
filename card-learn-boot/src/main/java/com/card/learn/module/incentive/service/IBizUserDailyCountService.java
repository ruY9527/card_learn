package com.card.learn.module.incentive.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.card.learn.module.incentive.model.entity.BizUserDailyCount;

/**
 * 用户每日计数实体服务（供跨模块只读访问，避免直接注入 Mapper）
 */
public interface IBizUserDailyCountService extends IService<BizUserDailyCount> {
}
