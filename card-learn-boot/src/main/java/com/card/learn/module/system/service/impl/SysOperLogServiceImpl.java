package com.card.learn.module.system.service.impl;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.card.learn.common.util.BeanConvertUtil;
import com.card.learn.module.system.model.dto.OperLogQueryDTO;
import com.card.learn.module.system.model.entity.SysOperLog;
import com.card.learn.module.system.model.vo.SysOperLogVO;
import com.card.learn.module.system.mapper.SysOperLogMapper;
import com.card.learn.module.system.service.ISysOperLogService;
import org.springframework.stereotype.Service;

/**
 * 操作日志Service实现
 */
@Service
public class SysOperLogServiceImpl extends ServiceImpl<SysOperLogMapper, SysOperLog> implements ISysOperLogService {

    @Override
    public Page<SysOperLog> pageLogs(OperLogQueryDTO queryDTO) {
        Page<SysOperLog> page = new Page<>(queryDTO.getPageNum(), queryDTO.getPageSize());
        return baseMapper.selectPageByCondition(page, queryDTO.getTitle());
    }

    @Override
    public void clearLogs() {
        baseMapper.deleteAll();
    }

    @Override
    public Page<SysOperLogVO> pageLogVOs(OperLogQueryDTO queryDTO) {
        Page<SysOperLog> logPage = pageLogs(queryDTO);
        Page<SysOperLogVO> voPage = new Page<>(logPage.getCurrent(), logPage.getSize(), logPage.getTotal());
        voPage.setRecords(BeanConvertUtil.convertList(logPage.getRecords(), SysOperLogVO.class));
        return voPage;
    }

    @Override
    public SysOperLogVO getLogVOById(Long operId) {
        return BeanConvertUtil.convert(getById(operId), SysOperLogVO.class);
    }

}
