package com.card.learn.module.content.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.card.learn.common.constant.AppMessages;
import com.card.learn.common.exception.BusinessException;
import com.card.learn.common.util.BeanConvertUtil;
import com.card.learn.module.content.model.dto.TagQueryDTO;
import com.card.learn.module.content.model.entity.BizSubject;
import com.card.learn.module.content.model.entity.BizTag;
import com.card.learn.module.content.model.vo.BizTagVO;
import com.card.learn.module.content.mapper.BizSubjectMapper;
import com.card.learn.module.content.mapper.BizTagMapper;
import com.card.learn.module.content.service.IBizTagService;
import com.card.learn.module.content.model.vo.TagVO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 标签Service实现
 */
@Service
@RequiredArgsConstructor
public class BizTagServiceImpl extends ServiceImpl<BizTagMapper, BizTag> implements IBizTagService {

    private final BizSubjectMapper subjectMapper;

    @Override
    public Page<TagVO> pageTags(TagQueryDTO queryDTO) {
        Page<BizTag> page = new Page<>(queryDTO.getPageNum(), queryDTO.getPageSize());
        baseMapper.selectPageByCondition(page, queryDTO.getTagName(), queryDTO.getSubjectId());

        Map<Long, String> subjectNameMap = subjectMapper.selectList(null)
                .stream()
                .collect(Collectors.toMap(BizSubject::getSubjectId, BizSubject::getSubjectName));

        Page<TagVO> voPage = new Page<>(queryDTO.getPageNum(), queryDTO.getPageSize(), page.getTotal());
        voPage.setRecords(page.getRecords().stream().map(tag -> {
            TagVO vo = new TagVO();
            vo.setTagId(tag.getTagId());
            vo.setTagName(tag.getTagName());
            vo.setSubjectId(tag.getSubjectId());
            vo.setSubjectName(tag.getSubjectId() != null ?
                    subjectNameMap.getOrDefault(tag.getSubjectId(), "") : AppMessages.GENERIC_TAG);
            return vo;
        }).collect(Collectors.toList()));

        return voPage;
    }

    @Override
    public List<BizTagVO> listTagVOs(Long subjectId) {
        if (subjectId == null) {
            return BeanConvertUtil.convertList(list(), BizTagVO.class);
        }
        List<BizTag> subjectTags = lambdaQuery()
                .eq(BizTag::getSubjectId, subjectId)
                .list();
        List<BizTag> commonTags = lambdaQuery()
                .isNull(BizTag::getSubjectId)
                .list();
        List<BizTag> merged = new ArrayList<>(subjectTags);
        merged.addAll(commonTags);
        return BeanConvertUtil.convertList(merged, BizTagVO.class);
    }

    @Override
    public void createTag(BizTag tag) {
        checkDuplicate(tag, false);
        save(tag);
    }

    @Override
    public void modifyTag(BizTag tag) {
        checkDuplicate(tag, true);
        updateById(tag);
    }

    /**
     * 校验同一科目下是否已存在同名标签
     *
     * @param tag         待校验标签
     * @param excludeSelf 是否排除自身（更新场景）
     */
    private void checkDuplicate(BizTag tag, boolean excludeSelf) {
        LambdaQueryWrapper<BizTag> wrapper = new LambdaQueryWrapper<BizTag>()
                .eq(BizTag::getTagName, tag.getTagName())
                .eq(tag.getSubjectId() != null, BizTag::getSubjectId, tag.getSubjectId())
                .isNull(tag.getSubjectId() == null, BizTag::getSubjectId);
        if (excludeSelf && tag.getTagId() != null) {
            wrapper.ne(BizTag::getTagId, tag.getTagId());
        }
        Long duplicateCount = baseMapper.selectCount(wrapper);
        if (duplicateCount != null && duplicateCount > 0) {
            throw new BusinessException(AppMessages.TAG_DUPLICATE_IN_SUBJECT);
        }
    }

}
