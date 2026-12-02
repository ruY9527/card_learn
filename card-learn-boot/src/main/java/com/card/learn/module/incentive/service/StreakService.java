package com.card.learn.module.incentive.service;

import com.card.learn.module.incentive.model.dto.StreakInfoDTO;

/**
 * 连续学习记录服务（供 learning 模块通过 Service 接口调用，避免跨模块注入 Mapper）
 */
public interface StreakService {

    /**
     * 查询用户连续学习记录，无记录返回 null
     */
    StreakInfoDTO getStreak(Long userId);

    /**
     * 维护连续学习记录：首次创建、同日幂等、连续递增、断签重置
     */
    void recordStudy(Long userId);
}
