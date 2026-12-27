package com.card.learn.module.learning.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.card.learn.module.learning.model.entity.BizUserProgress;
import com.card.learn.module.learning.model.vo.BizUserProgressVO;
import com.card.learn.module.learning.model.vo.DailyLearnTrendVO;
import com.card.learn.module.learning.model.vo.LearningStatsVO;
import com.card.learn.module.learning.model.vo.ProgressStatsVO;
import com.card.learn.module.learning.model.vo.SubjectLearnStatsVO;
import com.card.learn.module.learning.model.vo.UserLearnRankVO;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 用户学习进度Service
 */
public interface IBizUserProgressService extends IService<BizUserProgress> {

    /**
     * 总体学习统计
     */
    LearningStatsVO getOverallStats(Long userId);

    /**
     * 每日学习趋势
     */
    List<DailyLearnTrendVO> getDailyTrend(String startDate, Long userId);

    /**
     * 用户学习排行榜
     */
    List<UserLearnRankVO> getUserRanking(Integer limit);

    /**
     * 科目维度学习统计
     */
    List<SubjectLearnStatsVO> getSubjectStats(Long userId);

    /**
     * 按状态区间与时间区间统计进度条数
     */
    Long countByCondition(Long userId, Integer minStatus, Integer maxStatus,
                          LocalDateTime startTime, LocalDateTime endTime);

    /**
     * 更新（或新建）学习进度，内部处理复习时间与存在性判断
     */
    void updateProgress(BizUserProgress progress);

    /**
     * 查询用户学习进度VO列表（对外返回用，避免直接暴露实体）
     */
    List<BizUserProgressVO> listProgressVOs(Long userId);

    /**
     * 查询用户待复习进度VO列表（对外返回用，避免直接暴露实体）
     */
    List<BizUserProgressVO> listNeedReviewVOs(Long userId);

    /**
     * 统计学习进度各状态数量
     */
    ProgressStatsVO getProgressStats(Long userId, Long subjectId);

    /**
     * 按用户与卡片查询单条学习进度
     */
    BizUserProgress getByUserIdAndCardId(Long userId, Long cardId);
}
