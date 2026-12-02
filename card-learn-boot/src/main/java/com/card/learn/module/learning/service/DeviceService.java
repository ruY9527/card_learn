package com.card.learn.module.learning.service;

import com.card.learn.module.learning.model.dto.DeviceRegisterDTO;

/**
 * 用户设备推送服务
 */
public interface DeviceService {

    /**
     * 注册或更新用户设备推送令牌
     *
     * @param dto 设备注册参数
     */
    void registerDevice(DeviceRegisterDTO dto);
}
