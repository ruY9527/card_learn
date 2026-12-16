package com.card.learn.module.learning.service;

import com.card.learn.module.learning.model.dto.OfflineSyncPushDTO;
import com.card.learn.module.learning.model.vo.OfflineSyncPackVO;
import com.card.learn.module.learning.model.vo.OfflineSyncPushResultVO;
import com.card.learn.module.learning.model.vo.OfflineSyncStatusVO;

/**
 * 离线增量同步服务（v1.8 Phase 1）
 */
public interface IOfflineSyncService {

    /** 增量或全量拉取离线卡片包 */
    OfflineSyncPackVO pullPack(Long userId, Long subjectId, Long deckId, String updatedAfter);

    /** 幂等批量上行离线复习记录 */
    OfflineSyncPushResultVO pushEvents(Long userId, OfflineSyncPushDTO dto);

    /** 获取当前用户离线同步状态与可离线科目概览 */
    OfflineSyncStatusVO getStatus(Long userId);
}
