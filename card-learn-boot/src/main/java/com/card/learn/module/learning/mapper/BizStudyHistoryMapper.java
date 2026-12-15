package com.card.learn.module.learning.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.card.learn.module.learning.model.entity.BizStudyHistory;
import com.card.learn.module.learning.model.vo.DailyLearnTrendVO;
import com.card.learn.module.learning.model.vo.HourBucketVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 学习历史记录Mapper
 */
@Mapper
public interface BizStudyHistoryMapper extends BaseMapper<BizStudyHistory> {

    /**
     * 查询每日学习趋势（基于学习历史事件表，数据最准确）
     */
    List<DailyLearnTrendVO> selectDailyTrend(@Param("startDate") String startDate, @Param("userId") Long userId);

    /**
     * 查询用户日期范围内的学习历史
     */
    List<BizStudyHistory> selectByUserAndDateRange(@Param("userId") Long userId,
                                                    @Param("startTime") LocalDateTime startTime,
                                                    @Param("endTime") LocalDateTime endTime);

    /**
     * 统计 startTime 以来所有用户按小时桶的学习次数（学习习惯画像聚合）
     */
    List<HourBucketVO> selectHourBucketsSince(@Param("startTime") LocalDateTime startTime);

}
