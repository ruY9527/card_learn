-- ============================================================================
-- v2.1 幂等数据库迁移脚本：社区共享生态与留存增长
-- 创建日期：2026-12-19
-- ============================================================================

DROP PROCEDURE IF EXISTS sp_v21_add_column_if_missing;
DELIMITER $$
CREATE PROCEDURE sp_v21_add_column_if_missing(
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

-- 1. biz_user_deck 幂等扩展广场展示与版本字段
CALL sp_v21_add_column_if_missing('biz_user_deck', 'subject_id', 'subject_id BIGINT DEFAULT NULL COMMENT ''主关联科目ID''');
CALL sp_v21_add_column_if_missing('biz_user_deck', 'rating_avg', 'rating_avg DECIMAL(3,2) NOT NULL DEFAULT 0.00 COMMENT ''平均评分(0-5)''');
CALL sp_v21_add_column_if_missing('biz_user_deck', 'rating_count', 'rating_count INT NOT NULL DEFAULT 0 COMMENT ''评分人数''');
CALL sp_v21_add_column_if_missing('biz_user_deck', 'subscriber_count', 'subscriber_count INT NOT NULL DEFAULT 0 COMMENT ''订阅人数''');
CALL sp_v21_add_column_if_missing('biz_user_deck', 'content_version', 'content_version INT NOT NULL DEFAULT 1 COMMENT ''卡组内容版本号''');

DROP PROCEDURE IF EXISTS sp_v21_add_column_if_missing;

-- 2. sys_config 幂等新增推送与激励配置
INSERT IGNORE INTO sys_config (config_key, config_value, config_name, config_group, remark)
VALUES
  ('push.provider', 'NONE', '推送通道适配器类型', 'push', '可选: NONE/WECHAT_MINI/WEBHOOK'),
  ('push.wechat.template_id', '', '微信订阅消息模板ID', 'push', '微信小程序复习提醒订阅模板'),
  ('push.webhook.url', '', '通用推送Webhook地址', 'push', '启用WEBHOOK通道时POST JSON的目标URL'),
  ('incentive.exp.contribution_approved', '30', '共创审核采纳奖励经验值', 'incentive', '纠错反馈或图谱边通过审核奖励经验');

-- 3. 公开卡组订阅与增量同步表
CREATE TABLE IF NOT EXISTS biz_deck_subscription (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  user_id BIGINT NOT NULL COMMENT '订阅用户ID',
  deck_id BIGINT NOT NULL COMMENT '被订阅公开卡组ID',
  synced_version INT NOT NULL DEFAULT 0 COMMENT '已同步版本号',
  rating INT DEFAULT NULL COMMENT '用户评分(1-5)',
  last_synced_at DATETIME DEFAULT NULL COMMENT '上次同步时间',
  create_time DATETIME DEFAULT CURRENT_TIMESTAMP,
  UNIQUE KEY uk_user_deck (user_id, deck_id),
  INDEX idx_deck_id (deck_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='公开卡组订阅与增量同步表';

-- 4. 研友自习室小组表
CREATE TABLE IF NOT EXISTS biz_study_group (
  group_id BIGINT PRIMARY KEY AUTO_INCREMENT,
  group_name VARCHAR(64) NOT NULL COMMENT '小组名称',
  description VARCHAR(255) DEFAULT NULL COMMENT '小组简介',
  subject_id BIGINT DEFAULT NULL COMMENT '主攻科目ID',
  invite_code VARCHAR(12) NOT NULL COMMENT '邀请码',
  owner_id BIGINT NOT NULL COMMENT '组长用户ID',
  max_members INT NOT NULL DEFAULT 50 COMMENT '成员上限',
  member_count INT NOT NULL DEFAULT 1 COMMENT '当前成员数',
  daily_target_cards INT NOT NULL DEFAULT 20 COMMENT '每日打卡目标卡数',
  is_public TINYINT NOT NULL DEFAULT 1 COMMENT '是否公开招募: 1是 0否',
  create_time DATETIME DEFAULT CURRENT_TIMESTAMP,
  UNIQUE KEY uk_invite_code (invite_code),
  INDEX idx_public_subject (is_public, subject_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='研友自习室小组表';

-- 5. 研友小组成员表
CREATE TABLE IF NOT EXISTS biz_study_group_member (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  group_id BIGINT NOT NULL,
  user_id BIGINT NOT NULL,
  role VARCHAR(16) NOT NULL DEFAULT 'MEMBER' COMMENT 'OWNER/MEMBER',
  joined_at DATETIME DEFAULT CURRENT_TIMESTAMP,
  UNIQUE KEY uk_group_user (group_id, user_id),
  INDEX idx_user_id (user_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='研友小组成员表';

-- 6. 研友小组每日打卡表
CREATE TABLE IF NOT EXISTS biz_study_group_checkin (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  group_id BIGINT NOT NULL,
  user_id BIGINT NOT NULL,
  checkin_date DATE NOT NULL COMMENT '打卡日期',
  studied_cards INT NOT NULL DEFAULT 0 COMMENT '当日学习卡数',
  note VARCHAR(200) DEFAULT NULL COMMENT '打卡心得',
  create_time DATETIME DEFAULT CURRENT_TIMESTAMP,
  UNIQUE KEY uk_group_user_date (group_id, user_id, checkin_date),
  INDEX idx_group_date (group_id, checkin_date)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='研友小组每日打卡表';

-- 7. 共创贡献审核奖励幂等记录表
CREATE TABLE IF NOT EXISTS biz_contribution_reward (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  user_id BIGINT NOT NULL COMMENT '贡献者用户ID',
  contribution_type VARCHAR(32) NOT NULL COMMENT 'CARD_CORRECTION/GRAPH_EDGE/PUBLIC_DECK',
  ref_id BIGINT NOT NULL COMMENT '关联业务ID',
  exp_awarded INT NOT NULL DEFAULT 0 COMMENT '发放经验值',
  reviewer_id BIGINT DEFAULT NULL COMMENT '审核管理员ID',
  create_time DATETIME DEFAULT CURRENT_TIMESTAMP,
  UNIQUE KEY uk_type_ref (contribution_type, ref_id),
  INDEX idx_user_id (user_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='共创贡献审核奖励幂等记录表';
