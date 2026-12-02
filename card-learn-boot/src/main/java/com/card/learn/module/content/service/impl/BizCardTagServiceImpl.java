package com.card.learn.module.content.service.impl;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.card.learn.common.util.BeanConvertUtil;
import com.card.learn.module.content.model.entity.BizCardTag;
import com.card.learn.module.content.model.entity.BizTag;
import com.card.learn.module.content.model.vo.BizTagVO;
import com.card.learn.module.content.mapper.BizCardTagMapper;
import com.card.learn.module.content.service.IBizCardTagService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * 卡片标签关联Service实现
 */
@Service
public class BizCardTagServiceImpl extends ServiceImpl<BizCardTagMapper, BizCardTag> implements IBizCardTagService {

    @Override
    public List<BizTag> getTagsByCardId(Long cardId) {
        return baseMapper.selectTagsByCardId(cardId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void setCardTags(Long cardId, List<Long> tagIds) {
        // 先删除原有关联
        baseMapper.deleteByCardId(cardId);
        // 再插入新关联
        if (tagIds != null && !tagIds.isEmpty()) {
            baseMapper.batchInsert(cardId, tagIds);
        }
    }

    @Override
    public List<BizTagVO> listTagVOsByCardId(Long cardId) {
        return BeanConvertUtil.convertList(getTagsByCardId(cardId), BizTagVO.class);
    }

}
