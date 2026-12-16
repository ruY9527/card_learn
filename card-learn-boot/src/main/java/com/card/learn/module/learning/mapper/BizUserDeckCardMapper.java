package com.card.learn.module.learning.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.card.learn.module.learning.model.entity.BizUserDeckCard;
import com.card.learn.module.learning.model.vo.DeckCardVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 卡组卡片关联Mapper
 */
@Mapper
public interface BizUserDeckCardMapper extends BaseMapper<BizUserDeckCard> {

    /** 查询卡组内卡片摘要（含学习状态） */
    List<DeckCardVO> selectDeckCards(@Param("deckId") Long deckId,
                                     @Param("userId") Long userId,
                                     @Param("limit") Integer limit);

    /** 卡组内卡片数 */
    int countByDeck(@Param("deckId") Long deckId);

    /** 当前最大排序号（新增卡片追加用） */
    int maxSortOrder(@Param("deckId") Long deckId);
}
