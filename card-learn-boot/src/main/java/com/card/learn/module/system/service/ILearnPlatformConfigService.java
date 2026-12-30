package com.card.learn.module.system.service;

import com.card.learn.module.system.model.dto.LearnPlatformConfigDTO;

/**
 * 学习端全模块统一配置服务（v6.8）
 */
public interface ILearnPlatformConfigService {

    String CONFIG_KEY = "learn_platform_config";

    /** 获取当前生效配置（含内存缓存与默认值兜底） */
    LearnPlatformConfigDTO getConfig();

    /** 校验并保存配置（管理员调用） */
    LearnPlatformConfigDTO saveConfig(LearnPlatformConfigDTO dto);

    /** 重置为出厂默认配置（管理员调用） */
    LearnPlatformConfigDTO resetConfig();

    /** 构建一份完整默认配置 */
    LearnPlatformConfigDTO buildDefaultConfig();
}
