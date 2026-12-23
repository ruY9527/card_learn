package com.card.learn.module.learning.service;

import java.util.Map;

/**
 * 个人记忆资产全量备份与无损恢复服务（v2.8）
 */
public interface IMemoryBackupService {

    /** 导出当前用户完整记忆资产 JSON（不含敏感信息） */
    String exportArchive(Long userId);

    /** 预演统计或单事务幂等恢复进度/收藏/卡组/算法偏好 */
    Map<String, Object> restoreArchive(Long userId, String archive, boolean dryRun);
}
