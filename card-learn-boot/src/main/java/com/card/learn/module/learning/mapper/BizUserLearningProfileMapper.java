package com.card.learn.module.learning.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.card.learn.module.learning.model.entity.BizUserLearningProfile;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 用户学习习惯画像与提醒偏好 Mapper
 */
@Mapper
public interface BizUserLearningProfileMapper extends BaseMapper<BizUserLearningProfile> {

    /**
     * 按用户ID查询画像
     */
    BizUserLearningProfile selectByUserId(@Param("userId") Long userId);

    /**
     * 查询指定提醒小时且开启提醒的用户画像（提醒调度用）
     */
    List<BizUserLearningProfile> selectByReminderHour(@Param("hour") Integer hour);
}
