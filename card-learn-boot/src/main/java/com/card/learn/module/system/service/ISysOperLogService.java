package com.card.learn.module.system.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.IService;
import com.card.learn.module.system.model.dto.OperLogQueryDTO;
import com.card.learn.module.system.model.entity.SysOperLog;
import com.card.learn.module.system.model.vo.SysOperLogVO;

/**
 * 操作日志Service
 */
public interface ISysOperLogService extends IService<SysOperLog> {

    /**
     * 分页查询操作日志
     */
    Page<SysOperLog> pageLogs(OperLogQueryDTO queryDTO);

    /**
     * 清空所有日志
     */
    void clearLogs();

    /**
     * 分页查询操作日志VO（对外返回用，避免直接暴露实体）
     */
    Page<SysOperLogVO> pageLogVOs(OperLogQueryDTO queryDTO);

    /**
     * 根据主键查询操作日志VO（对外返回用，避免直接暴露实体）
     */
    SysOperLogVO getLogVOById(Long operId);

}
