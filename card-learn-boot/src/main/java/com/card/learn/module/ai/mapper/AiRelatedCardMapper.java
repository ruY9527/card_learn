package com.card.learn.module.ai.mapper;

import com.card.learn.module.content.model.entity.BizCard;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * AI 易混对比关联卡片检索 Mapper（SQL 见 resources/mapper/ai/AiRelatedCardMapper.xml）
 */
@Mapper
public interface AiRelatedCardMapper {

    /**
     * 同科目 + 共享标签的相关卡片（最多 limit 张）
     */
    List<BizCard> selectRelatedBySharedTags(@Param("cardId") Long cardId,
                                            @Param("subjectId") Long subjectId,
                                            @Param("limit") Integer limit);

    /**
     * 兜底：同科目其它卡片（无共享标签时使用）
     */
    List<BizCard> selectRelatedBySubject(@Param("subjectId") Long subjectId,
                                         @Param("cardId") Long cardId,
                                         @Param("limit") Integer limit);
}
