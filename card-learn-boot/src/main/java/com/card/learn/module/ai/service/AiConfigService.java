package com.card.learn.module.ai.service;

import com.card.learn.infrastructure.ai.LlmRuntimeConfig;
import com.card.learn.module.ai.model.dto.AiConfigUpdateDTO;
import com.card.learn.module.ai.model.vo.AiConfigTestVO;
import com.card.learn.module.ai.model.vo.AiConfigVO;

/**
 * AI 动态配置服务：从 sys_config 读取 ai.* 配置并短时缓存，后台修改后立即失效
 */
public interface AiConfigService {

    /**
     * 获取当前运行时配置快照（可能 enabled=false 或未配置）
     */
    LlmRuntimeConfig getRuntimeConfig();

    /**
     * 获取可用于真实调用的配置（未开启或未配置完整时抛出 BusinessException）
     */
    LlmRuntimeConfig getRequiredRuntimeConfig();

    /**
     * 获取管理后台配置视图（apiKey 脱敏）
     */
    AiConfigVO getConfigVO();

    /**
     * 更新配置（apiKey 留空不覆盖原值），并立即失效缓存
     */
    AiConfigVO updateConfig(AiConfigUpdateDTO dto);

    /**
     * 连通性测试：发送极简 ping 请求，返回耗时与模型响应
     */
    AiConfigTestVO testConnection();

    /**
     * 主动失效本地缓存
     */
    void invalidateCache();
}
