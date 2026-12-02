package com.card.learn.module.content.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.IService;
import com.card.learn.module.content.model.dto.MajorQueryDTO;
import com.card.learn.module.content.model.entity.BizMajor;
import com.card.learn.module.content.model.vo.BizMajorVO;

import java.util.List;

/**
 * 专业Service
 */
public interface IBizMajorService extends IService<BizMajor> {

    /**
     * 分页查询专业列表
     */
    Page<BizMajor> pageMajors(MajorQueryDTO queryDTO);

    /**
     * 查询全部专业VO（对外返回用，避免直接暴露实体）
     */
    List<BizMajorVO> listMajorVOs();

    /**
     * 分页查询专业VO（对外返回用，避免直接暴露实体）
     */
    Page<BizMajorVO> pageMajorVOs(MajorQueryDTO queryDTO);

}
