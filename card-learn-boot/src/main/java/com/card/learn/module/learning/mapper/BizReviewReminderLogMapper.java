package com.card.learn.module.learning.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.card.learn.module.learning.model.entity.BizReviewReminderLog;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDate;

/**
 * 复习提醒发送幂等日志 Mapper
 */
@Mapper
public interface BizReviewReminderLogMapper extends BaseMapper<BizReviewReminderLog> {

    /**
     * 统计某用户某日某渠道已发送记录数（幂等防重）
     */
    int countByUserDateChannel(@Param("userId") Long userId,
                               @Param("remindDate") LocalDate remindDate,
                               @Param("channel") String channel);
}
