-- ============================================================================
-- v1.5 数据库迁移：AI 伴学与智能复习系统
-- 目标库：MySQL 8 · card_learn
-- 特性：全脚本幂等，可重复执行（CREATE TABLE IF NOT EXISTS / INSERT IGNORE /
--       INFORMATION_SCHEMA 幂等加列 / NOT EXISTS 幂等菜单）。
-- 执行：mysql -u root -p card_learn < sql/V1.5_20261215_ai_and_smart_review.sql
-- ============================================================================

-- ----------------------------------------------------------------------------
-- 1. sys_config 默认配置
-- ----------------------------------------------------------------------------
INSERT IGNORE INTO `sys_config` (`config_key`, `config_value`, `config_name`, `config_type`, `description`) VALUES
('ai.enabled', 'false', 'AI功能总开关', 'boolean', 'AI 伴学与智能制卡总开关（true/false）'),
('ai.base_url', 'https://api.openai.com/v1', 'AI接口地址', 'string', 'OpenAI 兼容协议接口地址（支持 DeepSeek/Qwen/OpenAI 等）'),
('ai.api_key', '', 'AI接口密钥', 'string', 'API Key，后端返回前端时已脱敏，请勿在日志中打印'),
('ai.model', 'gpt-4o-mini', '默认对话模型', 'string', '默认 LLM 模型名称'),
('ai.timeout_seconds', '60', 'AI请求超时秒数', 'number', '单次 LLM 请求最大等待秒数'),
('ai.max_tokens', '2048', 'AI最大输出Token', 'number', '单次 LLM 请求最大输出 Token 数'),
('ai.daily_user_quota', '20', 'AI每日用户配额', 'number', '普通用户每日 AI 伴学调用上限'),
('smart_review.default_daily_cap', '30', '默认每日复习上限', 'number', '智能复习默认每日复习卡片上限'),
('smart_review.reminder_enabled', 'true', '智能复习提醒总开关', 'boolean', '复习提醒定时任务总开关');

-- ----------------------------------------------------------------------------
-- 2. 新增表：卡片 AI 伴学共享缓存
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `biz_card_ai_cache` (
  `id` BIGINT PRIMARY KEY AUTO_INCREMENT,
  `card_id` BIGINT NOT NULL COMMENT '卡片ID',
  `action_type` VARCHAR(32) NOT NULL COMMENT '类型: EXPLAIN / COMPARE',
  `content_hash` VARCHAR(64) NOT NULL COMMENT '卡片正反面内容SHA-256摘要，用于内容变更后自动失效',
  `result_markdown` MEDIUMTEXT NOT NULL COMMENT 'AI生成的Markdown结果',
  `related_card_ids` VARCHAR(255) DEFAULT NULL COMMENT '关联卡片ID列表(逗号分隔，COMPARE使用)',
  `model_name` VARCHAR(64) DEFAULT NULL COMMENT '生成使用的模型',
  `create_time` DATETIME DEFAULT CURRENT_TIMESTAMP,
  `update_time` DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  UNIQUE KEY `uk_card_action` (`card_id`, `action_type`),
  INDEX `idx_card_id` (`card_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='卡片AI伴学共享缓存表';

-- ----------------------------------------------------------------------------
-- 3. 新增表：费曼自测记录
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `biz_ai_feynman_record` (
  `id` BIGINT PRIMARY KEY AUTO_INCREMENT,
  `user_id` BIGINT NOT NULL COMMENT '用户ID',
  `card_id` BIGINT NOT NULL COMMENT '卡片ID',
  `user_answer` TEXT NOT NULL COMMENT '用户复述内容',
  `score` INT NOT NULL COMMENT 'AI综合评分(0-100)',
  `accuracy_score` INT DEFAULT NULL COMMENT '准确性得分(0-100)',
  `completeness_score` INT DEFAULT NULL COMMENT '完整性得分(0-100)',
  `feedback_markdown` TEXT NOT NULL COMMENT 'AI批改反馈与遗漏点',
  `suggested_status` TINYINT DEFAULT NULL COMMENT '建议掌握状态(0不熟 1模糊 2掌握)',
  `create_time` DATETIME DEFAULT CURRENT_TIMESTAMP,
  INDEX `idx_user_card` (`user_id`, `card_id`),
  INDEX `idx_user_time` (`user_id`, `create_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='费曼自测AI批改记录表';

-- ----------------------------------------------------------------------------
-- 4. 新增表：AI 调用审计与 Token 统计
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `biz_ai_usage_log` (
  `id` BIGINT PRIMARY KEY AUTO_INCREMENT,
  `user_id` BIGINT NOT NULL COMMENT '调用用户ID',
  `scene` VARCHAR(32) NOT NULL COMMENT '场景: CONVERT / EXPLAIN / COMPARE / FEYNMAN / TEST',
  `card_id` BIGINT DEFAULT NULL COMMENT '关联卡片ID(可选)',
  `model_name` VARCHAR(64) DEFAULT NULL COMMENT '模型名称',
  `prompt_tokens` INT DEFAULT 0 COMMENT '输入Token数',
  `completion_tokens` INT DEFAULT 0 COMMENT '输出Token数',
  `total_tokens` INT DEFAULT 0 COMMENT '总Token数',
  `latency_ms` INT DEFAULT 0 COMMENT '耗时(毫秒)',
  `cache_hit` TINYINT(1) DEFAULT 0 COMMENT '是否命中缓存(0否 1是)',
  `success` TINYINT(1) DEFAULT 1 COMMENT '是否成功(0否 1是)',
  `error_msg` VARCHAR(255) DEFAULT NULL COMMENT '失败原因摘要',
  `create_time` DATETIME DEFAULT CURRENT_TIMESTAMP,
  INDEX `idx_user_date` (`user_id`, `create_time`),
  INDEX `idx_scene_time` (`scene`, `create_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='AI调用审计日志表';

-- ----------------------------------------------------------------------------
-- 5. 新增表：用户学习习惯画像与提醒偏好
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `biz_user_learning_profile` (
  `id` BIGINT PRIMARY KEY AUTO_INCREMENT,
  `user_id` BIGINT NOT NULL COMMENT '用户ID',
  `active_hour_start` INT DEFAULT 20 COMMENT '高频活跃开始小时(0-23)',
  `active_hour_end` INT DEFAULT 22 COMMENT '高频活跃结束小时(0-23)',
  `daily_review_cap` INT DEFAULT 30 COMMENT '每日复习上限(10-200)',
  `reminder_enabled` TINYINT(1) DEFAULT 1 COMMENT '是否开启复习提醒(0关 1开)',
  `reminder_hour` INT DEFAULT 20 COMMENT '偏好提醒小时(0-23)',
  `quiet_hour_start` INT DEFAULT 23 COMMENT '免打扰开始小时',
  `quiet_hour_end` INT DEFAULT 7 COMMENT '免打扰结束小时',
  `email_reminder_enabled` TINYINT(1) DEFAULT 0 COMMENT '是否开启邮件提醒',
  `push_reminder_enabled` TINYINT(1) DEFAULT 1 COMMENT '是否开启站内/推送提醒',
  `last_profiled_time` DATETIME DEFAULT NULL COMMENT '上次画像计算时间',
  `create_time` DATETIME DEFAULT CURRENT_TIMESTAMP,
  `update_time` DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  UNIQUE KEY `uk_user_id` (`user_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='用户学习习惯画像与提醒偏好表';

-- ----------------------------------------------------------------------------
-- 6. 新增表：站内通知中心
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `biz_user_notification` (
  `id` BIGINT PRIMARY KEY AUTO_INCREMENT,
  `user_id` BIGINT NOT NULL COMMENT '接收用户ID',
  `type` VARCHAR(32) NOT NULL COMMENT '类型: REVIEW_REMINDER / SYSTEM / AUDIT',
  `title` VARCHAR(128) NOT NULL COMMENT '通知标题',
  `content` VARCHAR(512) NOT NULL COMMENT '通知正文',
  `extra_json` VARCHAR(512) DEFAULT NULL COMMENT '扩展跳转参数JSON(如dueCount,topCardIds)',
  `is_read` TINYINT(1) DEFAULT 0 COMMENT '是否已读(0未读 1已读)',
  `read_time` DATETIME DEFAULT NULL COMMENT '阅读时间',
  `create_time` DATETIME DEFAULT CURRENT_TIMESTAMP,
  INDEX `idx_user_read_time` (`user_id`, `is_read`, `create_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='用户站内通知表';

-- ----------------------------------------------------------------------------
-- 7. 新增表：提醒发送幂等日志
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `biz_review_reminder_log` (
  `id` BIGINT PRIMARY KEY AUTO_INCREMENT,
  `user_id` BIGINT NOT NULL COMMENT '用户ID',
  `remind_date` DATE NOT NULL COMMENT '提醒日期',
  `channel` VARCHAR(32) NOT NULL COMMENT '渠道: IN_APP / EMAIL / PUSH / WECHAT_SUB',
  `due_count` INT DEFAULT 0 COMMENT '触发时的待复习卡数',
  `status` TINYINT(1) DEFAULT 1 COMMENT '状态(1成功 0失败)',
  `error_msg` VARCHAR(255) DEFAULT NULL COMMENT '失败原因',
  `create_time` DATETIME DEFAULT CURRENT_TIMESTAMP,
  UNIQUE KEY `uk_user_date_channel` (`user_id`, `remind_date`, `channel`),
  INDEX `idx_remind_date` (`remind_date`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='复习提醒发送幂等日志表';

-- ----------------------------------------------------------------------------
-- 8. biz_user_progress 扩展 4 个字段（幂等）
-- ----------------------------------------------------------------------------
DROP PROCEDURE IF EXISTS `v15_add_column_if_not_exists`;
DELIMITER $$
CREATE PROCEDURE `v15_add_column_if_not_exists`(
    IN p_table VARCHAR(64),
    IN p_column VARCHAR(64),
    IN p_ddl VARCHAR(1000)
)
BEGIN
    IF NOT EXISTS (
        SELECT 1 FROM information_schema.COLUMNS
        WHERE TABLE_SCHEMA = DATABASE()
          AND TABLE_NAME = p_table
          AND COLUMN_NAME = p_column
    ) THEN
        SET @v15_s = p_ddl;
        PREPARE v15_stmt FROM @v15_s;
        EXECUTE v15_stmt;
        DEALLOCATE PREPARE v15_stmt;
    END IF;
END$$
DELIMITER ;

CALL `v15_add_column_if_not_exists`('biz_user_progress', 'fail_streak',
    'ALTER TABLE `biz_user_progress` ADD COLUMN `fail_streak` INT DEFAULT 0 COMMENT ''连续重来/不熟次数''');
CALL `v15_add_column_if_not_exists`('biz_user_progress', 'last_quality',
    'ALTER TABLE `biz_user_progress` ADD COLUMN `last_quality` INT DEFAULT NULL COMMENT ''上次SM-2质量评分(0-5)''');
CALL `v15_add_column_if_not_exists`('biz_user_progress', 'predicted_forget_date',
    'ALTER TABLE `biz_user_progress` ADD COLUMN `predicted_forget_date` DATE DEFAULT NULL COMMENT ''预测遗忘日期''');
CALL `v15_add_column_if_not_exists`('biz_user_progress', 'last_review_interval',
    'ALTER TABLE `biz_user_progress` ADD COLUMN `last_review_interval` INT DEFAULT 0 COMMENT ''上次复习间隔天数''');

DROP PROCEDURE IF EXISTS `v15_add_column_if_not_exists`;

-- ----------------------------------------------------------------------------
-- 9. 管理后台「系统管理 > AI 配置」菜单（幂等）
-- ----------------------------------------------------------------------------
INSERT INTO `sys_menu` (`menu_name`, `parent_id`, `order_num`, `path`, `component`, `perms`, `menu_type`)
SELECT 'AI 配置', p.menu_id, 7, 'system/ai-config', 'views/system/ai-config/index.vue', 'ai:config', 'C'
FROM `sys_menu` p
WHERE p.menu_name = '系统管理' AND p.menu_type = 'M'
  AND NOT EXISTS (
      SELECT 1 FROM (SELECT menu_id FROM `sys_menu` WHERE component = 'views/system/ai-config/index.vue') t
  )
LIMIT 1;

INSERT INTO `sys_role_menu` (`role_id`, `menu_id`)
SELECT r.role_id, m.menu_id
FROM `sys_role` r
JOIN `sys_menu` m ON m.component = 'views/system/ai-config/index.vue'
WHERE r.role_key IN ('admin', 'system_admin')
  AND NOT EXISTS (
      SELECT 1 FROM (SELECT role_id, menu_id FROM `sys_role_menu`) rm
      WHERE rm.role_id = r.role_id AND rm.menu_id = m.menu_id
  );
