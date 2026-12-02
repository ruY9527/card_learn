package com.card.learn.module.content.service.impl;

import lombok.RequiredArgsConstructor;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.card.learn.module.content.model.dto.SubjectQueryDTO;
import com.card.learn.module.content.model.entity.BizSubject;
import com.card.learn.module.content.mapper.BizSubjectMapper;
import com.card.learn.module.content.service.IBizSubjectService;
import com.card.learn.module.content.model.vo.SubjectVO;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * 科目Service实现
 */
@Service
@RequiredArgsConstructor
public class BizSubjectServiceImpl extends ServiceImpl<BizSubjectMapper, BizSubject> implements IBizSubjectService {

    private final BizSubjectMapper subjectMapper;

    @Override
    public List<SubjectVO> listSubjectsWithMajorName(Long majorId) {
        return subjectMapper.selectSubjectsWithMajorName(majorId);
    }

    @Override
    public Page<SubjectVO> pageSubjects(SubjectQueryDTO queryDTO) {
        Page<SubjectVO> page = new Page<>(queryDTO.getPageNum(), queryDTO.getPageSize());
        return subjectMapper.selectSubjectsPage(page, queryDTO.getMajorId(), queryDTO.getSubjectName());
    }

}