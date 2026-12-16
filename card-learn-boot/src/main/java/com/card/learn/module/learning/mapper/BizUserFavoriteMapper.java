package com.card.learn.module.learning.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.card.learn.module.learning.model.entity.BizUserFavorite;
import com.card.learn.module.learning.model.vo.FavoriteCardVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 用户收藏Mapper
 */
@Mapper
public interface BizUserFavoriteMapper extends BaseMapper<BizUserFavorite> {

    /** 分页查询个人收藏夹（卡片摘要 + 掌握状态 + 备注） */
    Page<FavoriteCardVO> selectFavoritePage(Page<FavoriteCardVO> page,
                                            @Param("userId") Long userId,
                                            @Param("subjectId") Long subjectId);
}
