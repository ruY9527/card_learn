package com.card.learn.module.learning.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.card.learn.module.learning.model.entity.BizUserDevice;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 用户设备Mapper
 */
@Mapper
public interface BizUserDeviceMapper extends BaseMapper<BizUserDevice> {

    BizUserDevice selectByDeviceToken(@Param("deviceToken") String deviceToken);

}
