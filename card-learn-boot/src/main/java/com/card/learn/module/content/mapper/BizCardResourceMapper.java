package com.card.learn.module.content.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.card.learn.module.content.model.entity.BizCardResource;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 卡片扩展资料 Mapper（v6.7）
 */
@Mapper
public interface BizCardResourceMapper extends BaseMapper<BizCardResource> {

    /**
     * 查询指定卡片可见资料（全部 PUBLIC + 指定用户的 PRIVATE）
     */
    List<BizCardResource> selectVisibleByCardId(@Param("cardId") Long cardId, @Param("userId") Long userId);

    /**
     * 批量查询多张卡片的公共扩展资料
     */
    List<BizCardResource> selectPublicByCardIds(@Param("cardIds") List<Long> cardIds);
}
