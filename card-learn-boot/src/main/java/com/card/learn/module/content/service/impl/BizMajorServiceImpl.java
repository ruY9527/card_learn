package com.card.learn.module.content.service.impl;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.card.learn.common.util.BeanConvertUtil;
import com.card.learn.module.content.model.dto.MajorQueryDTO;
import com.card.learn.module.content.model.entity.BizMajor;
import com.card.learn.module.content.model.vo.BizMajorVO;
import com.card.learn.module.content.mapper.BizMajorMapper;
import com.card.learn.module.content.service.IBizMajorService;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * 专业Service实现
 */
@Service
public class BizMajorServiceImpl extends ServiceImpl<BizMajorMapper, BizMajor> implements IBizMajorService {

    @Override
    public Page<BizMajor> pageMajors(MajorQueryDTO queryDTO) {
        Page<BizMajor> page = new Page<>(queryDTO.getPageNum(), queryDTO.getPageSize());
        return baseMapper.selectPageByCondition(page, queryDTO.getMajorName(), queryDTO.getStatus());
    }

    @Override
    public List<BizMajorVO> listMajorVOs() {
        return BeanConvertUtil.convertList(list(), BizMajorVO.class);
    }

    @Override
    public Page<BizMajorVO> pageMajorVOs(MajorQueryDTO queryDTO) {
        Page<BizMajor> majorPage = pageMajors(queryDTO);
        Page<BizMajorVO> voPage = new Page<>(majorPage.getCurrent(), majorPage.getSize(), majorPage.getTotal());
        voPage.setRecords(BeanConvertUtil.convertList(majorPage.getRecords(), BizMajorVO.class));
        return voPage;
    }

}
