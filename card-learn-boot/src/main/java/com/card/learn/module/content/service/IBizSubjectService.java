package com.card.learn.module.content.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.IService;
import com.card.learn.module.content.model.dto.SubjectQueryDTO;
import com.card.learn.module.content.model.entity.BizSubject;
import com.card.learn.module.content.model.vo.SubjectVO;

import java.util.List;

/**
 * 科目Service
 */
public interface IBizSubjectService extends IService<BizSubject> {

    /**
     * 查询科目列表（包含专业名称）
     */
    List<SubjectVO> listSubjectsWithMajorName(Long majorId);

    /**
     * 分页查询科目列表（包含专业名称）
     */
    Page<SubjectVO> pageSubjects(SubjectQueryDTO queryDTO);

}