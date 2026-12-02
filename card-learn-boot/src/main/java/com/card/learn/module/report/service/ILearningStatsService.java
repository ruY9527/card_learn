package com.card.learn.module.report.service;

import com.card.learn.module.learning.model.vo.DailyLearnTrendVO;
import com.card.learn.module.report.model.vo.DashboardStatsVO;
import com.card.learn.module.report.model.vo.DayLearnDetailVO;
import com.card.learn.module.learning.model.vo.LearningStatsVO;
import com.card.learn.module.learning.model.vo.SubjectLearnStatsVO;
import com.card.learn.module.learning.model.vo.UserLearnRankVO;

import java.util.List;

/**
 * 学习数据统计Service
 */
public interface ILearningStatsService {

    /**
     * 看板总览统计（专业、科目、卡片、标签数量）
     */
    DashboardStatsVO getDashboardStats();

    /**
     * 总体学习统计
     * @param userId 用户ID，null表示全局统计
     */
    LearningStatsVO getOverallStats(Long userId);

    /**
     * 每日学习趋势
     * @param userId 用户ID，null表示全局统计
     */
    List<DailyLearnTrendVO> getDailyTrend(Integer days, Long userId);

    /**
     * 用户学习排行榜
     */
    List<UserLearnRankVO> getUserRanking(Integer limit);

    /**
     * 科目维度学习统计
     * @param userId 用户ID，null表示全局统计
     */
    List<SubjectLearnStatsVO> getSubjectStats(Long userId);

    /**
     * 某日学习详情
     * @param userId 用户ID
     * @param date 日期 (yyyy-MM-dd)
     */
    DayLearnDetailVO getDayDetail(Long userId, String date);
}
