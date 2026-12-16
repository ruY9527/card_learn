package com.card.learn.module.learning.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.card.learn.module.learning.model.entity.BizQuizItem;
import com.card.learn.module.learning.quiz.ReportRow;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 快测题目明细Mapper
 */
@Mapper
public interface BizQuizItemMapper extends BaseMapper<BizQuizItem> {

    /** 查询会话明细并聚合卡片/科目/章节摘要，用于诊断报告 */
    List<ReportRow> selectReportRows(@Param("sessionId") Long sessionId);
}
