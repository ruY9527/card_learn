package com.card.learn.module.learning.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.card.learn.module.learning.model.entity.BizUserDeck;
import com.card.learn.module.learning.model.vo.UserDeckVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 用户自定义卡组Mapper
 */
@Mapper
public interface BizUserDeckMapper extends BaseMapper<BizUserDeck> {

    /** 查询用户卡组并聚合卡片数/掌握数 */
    List<UserDeckVO> selectDecksWithStats(@Param("userId") Long userId);

    /** 按分享码查卡组（用于预览/克隆） */
    BizUserDeck selectByShareCode(@Param("shareCode") String shareCode);

    /** 原子递增克隆次数 */
    int incrementCloneCount(@Param("deckId") Long deckId);
}
