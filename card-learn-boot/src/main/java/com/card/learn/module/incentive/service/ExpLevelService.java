package com.card.learn.module.incentive.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.card.learn.module.incentive.model.entity.BizUserLevel;
import com.card.learn.module.incentive.model.vo.ExpLogVO;
import com.card.learn.module.incentive.model.vo.UserLevelVO;

/**
 * 经验值与等级Service
 */
public interface ExpLevelService {

    /**
     * 发放经验值（同时刷新每日计数与每日目标进度）
     */
    void awardExp(Long userId, int exp, String sourceType, String sourceId, String description);

    /**
     * 发放经验值（同一用户、同一来源、同一来源ID当天只发放一次）
     *
     * @return 是否实际发放
     */
    boolean awardExpOnce(Long userId, int exp, String sourceType, String sourceId, String description);

    /**
     * 查询用户等级信息（不存在时惰性创建）
     */
    UserLevelVO getLevelInfo(Long userId);

    /**
     * 分页查询经验值流水
     */
    Page<ExpLogVO> getExpLogPage(Long userId, String sourceType, int pageNum, int pageSize);

    /**
     * 获取或创建用户等级记录
     */
    BizUserLevel getOrCreateUserLevel(Long userId);
}
