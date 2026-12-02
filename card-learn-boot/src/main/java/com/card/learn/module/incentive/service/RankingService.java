package com.card.learn.module.incentive.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.card.learn.module.incentive.model.vo.RankVO;

/**
 * 排行榜Service
 */
public interface RankingService {

    /**
     * 总经验排行
     */
    Page<RankVO> getTotalRank(int pageNum, int pageSize);

    /**
     * 周学习量排行
     */
    Page<RankVO> getWeekRank(int pageNum, int pageSize);

    /**
     * 连续天数排行
     */
    Page<RankVO> getStreakRank(int pageNum, int pageSize);

    /**
     * 查询指定用户排名
     */
    RankVO getUserRank(Long userId);
}
