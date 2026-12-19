package com.card.learn.module.content.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.card.learn.module.content.model.entity.BizCardEmbedding;
import org.apache.ibatis.annotations.Mapper;

/**
 * 卡片语义向量索引 Mapper（v2.0）
 */
@Mapper
public interface BizCardEmbeddingMapper extends BaseMapper<BizCardEmbedding> {
}
