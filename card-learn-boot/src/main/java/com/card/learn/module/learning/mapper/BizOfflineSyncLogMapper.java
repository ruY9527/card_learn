package com.card.learn.module.learning.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.card.learn.module.learning.model.entity.BizOfflineSyncLog;
import org.apache.ibatis.annotations.Mapper;

/**
 * 离线复习同步幂等日志 Mapper（v1.8）
 */
@Mapper
public interface BizOfflineSyncLogMapper extends BaseMapper<BizOfflineSyncLog> {
}
