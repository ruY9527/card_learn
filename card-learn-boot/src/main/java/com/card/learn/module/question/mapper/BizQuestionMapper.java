package com.card.learn.module.question.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.card.learn.module.question.model.dto.QuestionQueryDTO;
import com.card.learn.module.question.model.entity.BizQuestion;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;
import java.util.Map;

/**
 * 统一独立题库主表 Mapper（v7.2）
 */
@Mapper
public interface BizQuestionMapper extends BaseMapper<BizQuestion> {

    /**
     * 多维条件分页查询题目（支持科目/题源类型/年份/题型/关联卡片/用户作答筛选）
     */
    IPage<BizQuestion> selectQuestionPage(Page<BizQuestion> page,
                                          @Param("q") QuestionQueryDTO query,
                                          @Param("userId") Long userId);

    /**
     * 查询某张知识卡关联的所有有效题目（核心主考优先、真题优先）
     */
    List<BizQuestion> selectQuestionsByCardId(@Param("cardId") Long cardId);

    /**
     * 统计已关联至少一张已审通过卡片的题目数量
     */
    Long countLinkedQuestions();

    /**
     * 批量查询卡片关联题目的题源类型与真题年份（用于刷卡正面考频热力徽章，v7.3）
     */
    List<Map<String, Object>> selectCardExamMetaRows(@Param("cardIds") List<Long> cardIds);

    /**
     * 查询尚未关联任何已审通过知识卡的题目 ID 列表（供全库一键批量推卡使用，v7.3）
     */
    List<Long> selectUnlinkedQuestionIds(@Param("subjectId") Long subjectId, @Param("limit") int limit);

    /**
     * 统计各共享材料下的题目数量（v7.3）
     */
    List<Map<String, Object>> countQuestionsGroupByMaterial();
}
