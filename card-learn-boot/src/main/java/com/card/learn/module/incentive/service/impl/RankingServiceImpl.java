package com.card.learn.module.incentive.service.impl;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.card.learn.module.incentive.mapper.BizUserLevelMapper;
import com.card.learn.module.incentive.service.RankingService;
import com.card.learn.module.incentive.model.vo.RankVO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

/**
 * 排行榜Service实现
 */
@Service
@RequiredArgsConstructor
public class RankingServiceImpl implements RankingService {

    private final BizUserLevelMapper userLevelMapper;

    @Override
    public Page<RankVO> getTotalRank(int pageNum, int pageSize) {
        int offset = (pageNum - 1) * pageSize;
        int total = userLevelMapper.countTotalRank();
        return buildPage(pageNum, pageSize, total, userLevelMapper.selectTotalRank(offset, pageSize));
    }

    @Override
    public Page<RankVO> getWeekRank(int pageNum, int pageSize) {
        int offset = (pageNum - 1) * pageSize;
        int total = userLevelMapper.countWeekRank();
        return buildPage(pageNum, pageSize, total, userLevelMapper.selectWeekRank(offset, pageSize));
    }

    @Override
    public Page<RankVO> getStreakRank(int pageNum, int pageSize) {
        int offset = (pageNum - 1) * pageSize;
        int total = userLevelMapper.countStreakRank();
        return buildPage(pageNum, pageSize, total, userLevelMapper.selectStreakRank(offset, pageSize));
    }

    @Override
    public RankVO getUserRank(Long userId) {
        return userLevelMapper.selectUserRank(userId);
    }

    private Page<RankVO> buildPage(int pageNum, int pageSize, int total, List<RankVO> records) {
        Page<RankVO> page = new Page<>(pageNum, pageSize, total);
        page.setRecords(records != null ? records : new ArrayList<>());
        return page;
    }
}
