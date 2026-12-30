package com.card.learn.module.question.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.card.learn.module.question.model.entity.BizQuestionCardRel;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;
import java.util.Map;

/**
 * 题卡 M:N 语义关联 Mapper（v7.2）
 */
@Mapper
public interface BizQuestionCardRelMapper extends BaseMapper<BizQuestionCardRel> {

    /**
     * 按题目 ID 集合批量查询关联记录
     */
    List<BizQuestionCardRel> selectByQuestionIds(@Param("questionIds") List<Long> questionIds,
                                                 @Param("onlyApproved") boolean onlyApproved);

    /**
     * 按卡片 ID 批量统计关联题目数（供管理端卡片列表/学习端角标使用）
     */
    List<Map<String, Object>> countQuestionsByCardIds(@Param("cardIds") List<Long> cardIds);
}
