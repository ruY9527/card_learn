package com.card.learn.module.system.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.IService;
import com.card.learn.module.system.model.dto.RequestLogQueryDTO;
import com.card.learn.module.system.model.entity.SysRequestLog;
import com.card.learn.module.system.model.vo.RequestLogStatsVO;
import com.card.learn.module.system.model.vo.SysRequestLogVO;

/**
 * 系统请求日志Service
 */
public interface ISysRequestLogService extends IService<SysRequestLog> {

    /**
     * 异步保存请求日志（不影响主业务流程）
     */
    void saveLogAsync(SysRequestLog log);

    /**
     * 分页查询日志
     */
    Page<SysRequestLog> pageLogs(RequestLogQueryDTO queryDTO);

    /**
     * 清理指定天数之前的日志
     */
    int cleanLogs(int days);

    /**
     * 分页查询日志VO（对外返回用，避免直接暴露实体）
     */
    Page<SysRequestLogVO> pageLogVOs(RequestLogQueryDTO queryDTO);

    /**
     * 根据主键查询日志VO（对外返回用，避免直接暴露实体）
     */
    SysRequestLogVO getLogVOById(Long id);

    /**
     * 统计日志总数、成功数、失败数与当日数量
     */
    RequestLogStatsVO getStats();

}
