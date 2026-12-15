package com.card.learn.module.ai.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.card.learn.module.ai.model.entity.BizAiUsageLog;
import com.card.learn.module.ai.model.vo.AiUsageDailyVO;
import com.card.learn.module.ai.model.vo.AiUsageSummaryVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;
import java.util.List;

/**
 * AI 调用审计日志 Mapper
 */
@Mapper
public interface BizAiUsageLogMapper extends BaseMapper<BizAiUsageLog> {

    /**
     * 统计时间区间内调用汇总
     */
    AiUsageSummaryVO selectUsageSummary(@Param("start") LocalDateTime start,
                                        @Param("end") LocalDateTime end);

    /**
     * 按天统计时间区间内调用量
     */
    List<AiUsageDailyVO> selectDailyUsage(@Param("start") LocalDateTime start,
                                          @Param("end") LocalDateTime end);
}
