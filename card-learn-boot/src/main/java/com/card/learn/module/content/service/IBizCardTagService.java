package com.card.learn.module.content.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.card.learn.module.content.model.entity.BizCardTag;
import com.card.learn.module.content.model.entity.BizTag;
import com.card.learn.module.content.model.vo.BizTagVO;

import java.util.List;

/**
 * 卡片标签关联Service
 */
public interface IBizCardTagService extends IService<BizCardTag> {

    /**
     * 获取卡片的标签列表
     */
    List<BizTag> getTagsByCardId(Long cardId);

    /**
     * 设置卡片的标签（先删后插）
     */
    void setCardTags(Long cardId, List<Long> tagIds);

    /**
     * 获取卡片的标签VO列表（对外返回用，避免直接暴露实体）
     */
    List<BizTagVO> listTagVOsByCardId(Long cardId);

}
