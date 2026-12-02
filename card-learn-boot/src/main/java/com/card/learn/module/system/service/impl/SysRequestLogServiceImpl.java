package com.card.learn.module.system.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.card.learn.common.util.BeanConvertUtil;
import com.card.learn.module.system.model.dto.RequestLogQueryDTO;
import com.card.learn.module.system.model.entity.SysRequestLog;
import com.card.learn.module.system.model.vo.RequestLogStatsVO;
import com.card.learn.module.system.model.vo.SysRequestLogVO;
import com.card.learn.module.system.mapper.SysRequestLogMapper;
import com.card.learn.module.system.service.ISysRequestLogService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;

/**
 * 系统请求日志Service实现
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SysRequestLogServiceImpl extends ServiceImpl<SysRequestLogMapper, SysRequestLog> implements ISysRequestLogService {

    private static final String STATUS_SUCCESS = "1";
    private static final String STATUS_FAIL = "0";

    private final SysRequestLogMapper requestLogMapper;

    @Async("logAsyncExecutor")
    @Override
    public void saveLogAsync(SysRequestLog requestLog) {
        log.info("【异步日志】开始保存日志: {} {}", requestLog.getRequestMethod(), requestLog.getRequestUrl());
        try {
            requestLog.setCreateTime(LocalDateTime.now());
            boolean saved = this.save(requestLog);
            if (saved) {
                log.info("【异步日志】日志保存成功, ID={}", requestLog.getId());
            } else {
                log.warn("【异步日志】日志保存失败（save返回false）");
            }
        } catch (Exception e) {
            log.error("【异步日志】保存请求日志失败: {}", e.getMessage(), e);
        }
    }

    @Override
    public Page<SysRequestLog> pageLogs(RequestLogQueryDTO queryDTO) {
        Page<SysRequestLog> page = new Page<>(queryDTO.getPageNum(), queryDTO.getPageSize());
        return requestLogMapper.selectPageByCondition(page, queryDTO);
    }

    /**
     * 清理指定天数之前的日志
     */
    @Override
    public int cleanLogs(int days) {
        LocalDateTime threshold = LocalDateTime.now().minusDays(days);
        return requestLogMapper.deleteByCreateTimeBefore(threshold);
    }

    @Override
    public Page<SysRequestLogVO> pageLogVOs(RequestLogQueryDTO queryDTO) {
        Page<SysRequestLog> logPage = pageLogs(queryDTO);
        Page<SysRequestLogVO> voPage = new Page<>(logPage.getCurrent(), logPage.getSize(), logPage.getTotal());
        voPage.setRecords(BeanConvertUtil.convertList(logPage.getRecords(), SysRequestLogVO.class));
        return voPage;
    }

    @Override
    public SysRequestLogVO getLogVOById(Long id) {
        return BeanConvertUtil.convert(getById(id), SysRequestLogVO.class);
    }

    @Override
    public RequestLogStatsVO getStats() {
        RequestLogStatsVO stats = new RequestLogStatsVO();
        stats.setTotal(count());
        stats.setSuccess(count(new LambdaQueryWrapper<SysRequestLog>()
                .eq(SysRequestLog::getStatus, STATUS_SUCCESS)));
        stats.setFail(count(new LambdaQueryWrapper<SysRequestLog>()
                .eq(SysRequestLog::getStatus, STATUS_FAIL)));
        stats.setToday(count(new LambdaQueryWrapper<SysRequestLog>()
                .ge(SysRequestLog::getCreateTime, LocalDateTime.now().toLocalDate().atStartOfDay())));
        return stats;
    }

}
