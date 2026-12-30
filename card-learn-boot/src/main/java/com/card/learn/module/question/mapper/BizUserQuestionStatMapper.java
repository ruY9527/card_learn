package com.card.learn.module.question.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.card.learn.module.question.model.entity.BizUserQuestionStat;
import org.apache.ibatis.annotations.Mapper;

/**
 * 用户单题聚合统计 Mapper（v7.2）
 */
@Mapper
public interface BizUserQuestionStatMapper extends BaseMapper<BizUserQuestionStat> {
}
