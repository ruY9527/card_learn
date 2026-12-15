package com.card.learn.module.ai.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.card.learn.module.ai.model.entity.BizCardAiCache;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 卡片 AI 伴学共享缓存 Mapper
 */
@Mapper
public interface BizCardAiCacheMapper extends BaseMapper<BizCardAiCache> {

    /**
     * 按卡片 + 类型查询缓存（SQL 见 resources/mapper/ai/BizCardAiCacheMapper.xml）
     */
    BizCardAiCache selectByCardAndAction(@Param("cardId") Long cardId, @Param("actionType") String actionType);
}
