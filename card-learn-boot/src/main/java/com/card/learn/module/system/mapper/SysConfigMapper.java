package com.card.learn.module.system.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.card.learn.module.system.model.entity.SysConfig;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 系统配置Mapper
 */
@Mapper
public interface SysConfigMapper extends BaseMapper<SysConfig> {

    SysConfig selectByKey(@Param("configKey") String configKey);

    List<SysConfig> selectAll();

}