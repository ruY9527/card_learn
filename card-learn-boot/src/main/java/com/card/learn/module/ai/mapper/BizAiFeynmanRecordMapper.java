package com.card.learn.module.ai.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.card.learn.module.ai.model.entity.BizAiFeynmanRecord;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 费曼自测记录 Mapper
 */
@Mapper
public interface BizAiFeynmanRecordMapper extends BaseMapper<BizAiFeynmanRecord> {

    /**
     * 查询用户在指定卡片的历史费曼自测记录（按时间倒序）
     */
    List<BizAiFeynmanRecord> selectHistory(@Param("userId") Long userId,
                                           @Param("cardId") Long cardId,
                                           @Param("limit") Integer limit);
}
