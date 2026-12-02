package com.card.learn.module.content.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.IService;
import com.card.learn.module.content.model.dto.TagQueryDTO;
import com.card.learn.module.content.model.entity.BizTag;
import com.card.learn.module.content.model.vo.BizTagVO;
import com.card.learn.module.content.model.vo.TagVO;

import java.util.List;

/**
 * 标签Service
 */
public interface IBizTagService extends IService<BizTag> {

    /**
     * 分页查询标签（包含科目名称）
     */
    Page<TagVO> pageTags(TagQueryDTO queryDTO);

    /**
     * 查询标签VO列表（subjectId 为空时返回全部；不为空时返回该科目的专有标签与通用标签）
     */
    List<BizTagVO> listTagVOs(Long subjectId);

    /**
     * 新增标签（同科目下重名时抛出业务异常）
     */
    void createTag(BizTag tag);

    /**
     * 更新标签（同科目下重名时抛出业务异常）
     */
    void modifyTag(BizTag tag);

}
