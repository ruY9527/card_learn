-- ============================================================================
-- v1.8 幂等数据库迁移脚本：离线增量同步幂等去重表
-- 创建日期：2026-12-16
-- ============================================================================

CREATE TABLE IF NOT EXISTS biz_offline_sync_log (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  user_id BIGINT NOT NULL COMMENT '用户ID',
  client_event_id VARCHAR(64) NOT NULL COMMENT '客户端生成的幂等事件UUID',
  card_id BIGINT NOT NULL COMMENT '卡片ID',
  quality INT NOT NULL COMMENT '复习质量评分(0-5)',
  reviewed_at DATETIME NOT NULL COMMENT '客户端离线复习时间',
  synced_at DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '服务端同步入库时间',
  UNIQUE KEY uk_user_client_event (user_id, client_event_id),
  INDEX idx_user_synced (user_id, synced_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='离线复习上行同步幂等日志表';
