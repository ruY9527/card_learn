package com.card.learn.module.learning.service.impl;

import com.card.learn.common.constant.AppConstants;
import com.card.learn.module.learning.model.dto.DeviceRegisterDTO;
import com.card.learn.module.learning.model.entity.BizUserDevice;
import com.card.learn.module.learning.mapper.BizUserDeviceMapper;
import com.card.learn.module.learning.service.DeviceService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/**
 * 用户设备推送服务实现
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class DeviceServiceImpl implements DeviceService {

    private final BizUserDeviceMapper deviceMapper;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void registerDevice(DeviceRegisterDTO dto) {
        BizUserDevice device = deviceMapper.selectByDeviceToken(dto.getDeviceToken());

        if (device == null) {
            device = new BizUserDevice();
            device.setUserId(dto.getUserId());
            device.setDeviceToken(dto.getDeviceToken());
            device.setDeviceType(dto.getDeviceType());
            device.setPushEnabled(AppConstants.PUSH_ENABLED);
            device.setLastActiveTime(LocalDateTime.now());
            deviceMapper.insert(device);
            log.info("设备注册成功, userId={}, deviceType={}", dto.getUserId(), dto.getDeviceType());
        } else {
            device.setUserId(dto.getUserId());
            device.setLastActiveTime(LocalDateTime.now());
            deviceMapper.updateById(device);
            log.debug("设备信息更新, userId={}", dto.getUserId());
        }
    }
}
