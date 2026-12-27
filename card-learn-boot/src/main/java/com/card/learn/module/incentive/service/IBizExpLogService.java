package com.card.learn.module.incentive.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.card.learn.module.incentive.model.entity.BizExpLog;

/**
 * 经验流水实体服务（供跨模块只读访问，避免直接注入 Mapper）
 */
public interface IBizExpLogService extends IService<BizExpLog> {
}
