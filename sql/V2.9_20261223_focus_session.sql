-- ============================================================================
-- v2.9 幂等数据库迁移脚本：沉浸式专注番茄钟会话表
-- 创建日期：2026-12-23
-- 说明：仅 CREATE TABLE IF NOT EXISTS，可安全重复执行
-- ============================================================================

CREATE TABLE IF NOT EXISTS biz_focus_session (
  session_id BIGINT PRIMARY KEY AUTO_INCREMENT COMMENT '专注会话ID',
  user_id BIGINT NOT NULL COMMENT '用户ID',
  subject_id BIGINT DEFAULT NULL COMMENT '关联科目ID',
  chapter_id BIGINT DEFAULT NULL COMMENT '关联章节ID',
  group_id BIGINT DEFAULT NULL COMMENT '关联研友自习室小组ID',
  mode VARCHAR(16) NOT NULL DEFAULT 'POMODORO' COMMENT 'POMODORO/CUSTOM',
  planned_minutes INT NOT NULL DEFAULT 25 COMMENT '计划专注分钟数',
  actual_minutes INT NOT NULL DEFAULT 0 COMMENT '实际专注分钟数',
  completed_cards INT NOT NULL DEFAULT 0 COMMENT '本轮完成卡片数',
  status VARCHAR(16) NOT NULL DEFAULT 'RUNNING' COMMENT 'RUNNING/COMPLETED/ABORTED',
  started_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  finished_at DATETIME DEFAULT NULL,
  INDEX idx_user_started (user_id, started_at),
  INDEX idx_group_status (group_id, status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='沉浸式专注番茄钟会话表';
