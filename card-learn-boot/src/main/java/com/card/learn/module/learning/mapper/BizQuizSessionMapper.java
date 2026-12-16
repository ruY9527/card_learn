package com.card.learn.module.learning.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.card.learn.module.learning.model.entity.BizQuizSession;
import com.card.learn.module.learning.model.vo.QuizHistoryVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 快测会话Mapper
 */
@Mapper
public interface BizQuizSessionMapper extends BaseMapper<BizQuizSession> {

    /** 个人历史快测记录（分数趋势） */
    Page<QuizHistoryVO> selectHistory(Page<QuizHistoryVO> page, @Param("userId") Long userId);
}
