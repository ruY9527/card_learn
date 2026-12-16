package com.card.learn.module.content.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.card.learn.module.content.model.entity.BizTransferLog;
import org.apache.ibatis.annotations.Mapper;

/**
 * 批量导入导出审计日志 Mapper（v1.7）
 */
@Mapper
public interface BizTransferLogMapper extends BaseMapper<BizTransferLog> {
}
