package com.card.learn.module.system.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.card.learn.module.system.model.entity.SysConfig;
import com.card.learn.module.system.model.dto.SprintConfigDTO;
import com.card.learn.module.system.model.vo.SysConfigVO;

import java.util.List;

/**
 * 系统配置Service
 */
public interface ISysConfigService extends IService<SysConfig> {

    /**
     * 根据配置键获取配置值
     * @param configKey 配置键
     * @return 配置值
     */
    String getConfigValue(String configKey);

    /**
     * 根据配置键获取配置对象
     * @param configKey 配置键
     * @return 配置对象
     */
    SysConfig getConfigByKey(String configKey);

    /**
     * 更新配置值
     * @param configKey 配置键
     * @param configValue 配置值
     * @return 是否成功
     */
    boolean updateConfigValue(String configKey, String configValue);

    /**
     * 获取所有配置列表
     * @return 配置列表
     */
    List<SysConfig> getAllConfigs();

    /**
     * 获取冲刺配置（小程序和管理端使用）
     * @return 冲刺配置DTO
     */
    SprintConfigDTO getSprintConfig();

    /**
     * 根据配置键获取配置VO（对外返回用，避免直接暴露实体）
     * @param configKey 配置键
     * @return 配置VO
     */
    SysConfigVO getConfigVOByKey(String configKey);

    /**
     * 获取所有配置VO列表（对外返回用，避免直接暴露实体）
     * @return 配置VO列表
     */
    List<SysConfigVO> listConfigVOs();

}