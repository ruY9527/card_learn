package com.card.learn.module.question.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.card.learn.module.question.model.entity.BizQuestionSource;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;
import java.util.Map;

/**
 * 题目来源 Mapper（v7.2）
 */
@Mapper
public interface BizQuestionSourceMapper extends BaseMapper<BizQuestionSource> {

    /**
     * 统计各题源下未删除题目数量（key: sourceId, cnt）
     */
    List<Map<String, Object>> countQuestionsGroupBySource();

    /**
     * 统计真题题目总数（UNIFIED_EXAM + SCHOOL_EXAM）
     */
    Long countRealExamQuestions(@Param("status") String status);
}
