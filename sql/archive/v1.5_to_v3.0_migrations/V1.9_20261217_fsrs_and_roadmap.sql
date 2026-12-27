-- ============================================================================
-- v1.9 幂等数据库迁移脚本：FSRS-4.5 记忆算法与自适应备考路线图
-- 创建日期：2026-12-17
-- ============================================================================

DROP PROCEDURE IF EXISTS sp_v19_add_column_if_missing;
DELIMITER $$
CREATE PROCEDURE sp_v19_add_column_if_missing(
  IN p_table VARCHAR(64),
  IN p_column VARCHAR(64),
  IN p_ddl VARCHAR(512)
)
BEGIN
  IF NOT EXISTS (
    SELECT 1 FROM INFORMATION_SCHEMA.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = p_table
      AND COLUMN_NAME = p_column
  ) THEN
    SET @sql_stmt = CONCAT('ALTER TABLE ', p_table, ' ADD COLUMN ', p_ddl);
    PREPARE stmt FROM @sql_stmt;
    EXECUTE stmt;
    DEALLOCATE PREPARE stmt;
  END IF;
END$$
DELIMITER ;

-- 1. biz_user_progress 幂等扩展 FSRS 状态字段
CALL sp_v19_add_column_if_missing('biz_user_progress', 'fsrs_stability', 'fsrs_stability DOUBLE DEFAULT NULL COMMENT ''FSRS记忆稳定性S(天)''');
CALL sp_v19_add_column_if_missing('biz_user_progress', 'fsrs_difficulty', 'fsrs_difficulty DOUBLE DEFAULT NULL COMMENT ''FSRS卡片难度D(1.0-10.0)''');
CALL sp_v19_add_column_if_missing('biz_user_progress', 'fsrs_state', 'fsrs_state VARCHAR(16) DEFAULT ''NEW'' COMMENT ''FSRS状态: NEW/LEARNING/REVIEW/RELEARNING''');
CALL sp_v19_add_column_if_missing('biz_user_progress', 'last_review_time', 'last_review_time DATETIME DEFAULT NULL COMMENT ''上次复习时间(用于计算elapsedDays)''');

-- 2. biz_user_learning_profile 幂等扩展算法偏好字段
CALL sp_v19_add_column_if_missing('biz_user_learning_profile', 'scheduler_algorithm', 'scheduler_algorithm VARCHAR(16) NOT NULL DEFAULT ''SM2'' COMMENT ''调度算法: SM2 / FSRS''');
CALL sp_v19_add_column_if_missing('biz_user_learning_profile', 'desired_retention', 'desired_retention DECIMAL(4,2) NOT NULL DEFAULT 0.90 COMMENT ''FSRS目标记忆保留率(0.80-0.95)''');

DROP PROCEDURE IF EXISTS sp_v19_add_column_if_missing;

-- 3. 自适应备考路线图主表
CREATE TABLE IF NOT EXISTS biz_study_roadmap (
  roadmap_id BIGINT PRIMARY KEY AUTO_INCREMENT COMMENT '路线图ID',
  user_id BIGINT NOT NULL COMMENT '用户ID',
  title VARCHAR(128) NOT NULL COMMENT '计划名称',
  target_exam_date DATE NOT NULL COMMENT '目标考试日期',
  subject_ids_json VARCHAR(255) NOT NULL COMMENT '包含科目ID列表JSON',
  daily_new_cards INT NOT NULL DEFAULT 20 COMMENT '每日计划新学卡片数(5-100)',
  daily_minutes INT NOT NULL DEFAULT 45 COMMENT '每日预计投入分钟数',
  sprint_reserve_days INT NOT NULL DEFAULT 14 COMMENT '考前冲刺留白天数(0-60)',
  total_target_cards INT NOT NULL DEFAULT 0 COMMENT '规划时总目标卡片数',
  status VARCHAR(16) NOT NULL DEFAULT 'ACTIVE' COMMENT 'ACTIVE/PAUSED/COMPLETED',
  last_replanned_at DATETIME DEFAULT NULL COMMENT '上次重排时间',
  create_time DATETIME DEFAULT CURRENT_TIMESTAMP,
  update_time DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  INDEX idx_user_status (user_id, status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='自适应备考路线图主表';

-- 4. 备考路线图周章节里程碑表
CREATE TABLE IF NOT EXISTS biz_roadmap_milestone (
  milestone_id BIGINT PRIMARY KEY AUTO_INCREMENT COMMENT '里程碑ID',
  roadmap_id BIGINT NOT NULL COMMENT '路线图ID',
  week_index INT NOT NULL COMMENT '第几周(1..N)',
  start_date DATE NOT NULL COMMENT '本周开始日期',
  end_date DATE NOT NULL COMMENT '本周结束日期',
  subject_id BIGINT NOT NULL COMMENT '科目ID',
  chapter_id BIGINT DEFAULT NULL COMMENT '章节ID(NULL表示未归类卡片)',
  chapter_name VARCHAR(128) DEFAULT NULL COMMENT '章节名称快照',
  target_cards INT NOT NULL DEFAULT 0 COMMENT '本周目标新学卡数',
  completed_cards INT NOT NULL DEFAULT 0 COMMENT '已完成学习卡数',
  status VARCHAR(16) NOT NULL DEFAULT 'PENDING' COMMENT 'PENDING/ON_TRACK/BEHIND/COMPLETED',
  create_time DATETIME DEFAULT CURRENT_TIMESTAMP,
  update_time DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  INDEX idx_roadmap_week (roadmap_id, week_index),
  INDEX idx_roadmap_date (roadmap_id, start_date, end_date)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='备考路线图周章节里程碑表';
