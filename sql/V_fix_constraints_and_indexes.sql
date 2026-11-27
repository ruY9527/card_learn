-- ============================================================================
-- 迁移脚本：约束与索引修复（对应审计报告 6.1 / 2.1、2.2)
-- 目标库：MySQL 8 · card_learn
-- 特性：幂等，可重复执行；所有"新增索引/唯一约束"均先检查是否已存在。
-- 执行：mysql -u root -p card_learn < V_fix_constraints_and_indexes.sql
-- 说明：本脚本只做结构/约束修复与重复数据清理，不删除业务功能数据。
-- ============================================================================

-- 通用 helper：索引不存在时才添加
DROP PROCEDURE IF EXISTS add_index_if_not_exists;
DELIMITER $$
CREATE PROCEDURE add_index_if_not_exists(
    IN p_table VARCHAR(64),
    IN p_index VARCHAR(64),
    IN p_ddl   VARCHAR(1000)
)
BEGIN
    IF NOT EXISTS (
        SELECT 1 FROM information_schema.STATISTICS
        WHERE TABLE_SCHEMA = DATABASE()
          AND TABLE_NAME  = p_table
          AND INDEX_NAME  = p_index
    ) THEN
        SET @s = p_ddl;
        PREPARE stmt FROM @s;
        EXECUTE stmt;
        DEALLOCATE PREPARE stmt;
    END IF;
END$$
DELIMITER ;

-- 通用 helper：索引存在时删除
DROP PROCEDURE IF EXISTS drop_index_if_exists;
DELIMITER $$
CREATE PROCEDURE drop_index_if_exists(
    IN p_table VARCHAR(64),
    IN p_index VARCHAR(64)
)
BEGIN
    IF EXISTS (
        SELECT 1 FROM information_schema.STATISTICS
        WHERE TABLE_SCHEMA = DATABASE()
          AND TABLE_NAME  = p_table
          AND INDEX_NAME  = p_index
    ) THEN
        SET @s = CONCAT('ALTER TABLE `', p_table, '` DROP INDEX `', p_index, '`');
        PREPARE stmt FROM @s;
        EXECUTE stmt;
        DEALLOCATE PREPARE stmt;
    END IF;
END$$
DELIMITER ;

-- ----------------------------------------------------------------------------
-- 1) sys_user
--    - email 由 NOT NULL DEFAULT '' 改为 DEFAULT NULL，并把历史 '' 归一为 NULL
--      （MySQL 唯一索引允许多个 NULL，从而不再与 uk_email 冲突）
--    - username 增加唯一索引
-- ----------------------------------------------------------------------------
ALTER TABLE `sys_user`
    MODIFY COLUMN `email` VARCHAR(100) DEFAULT NULL COMMENT '邮箱';

UPDATE `sys_user` SET `email` = NULL WHERE `email` = '';

CALL add_index_if_not_exists('sys_user', 'uk_username',
    'ALTER TABLE `sys_user` ADD UNIQUE KEY `uk_username` (`username`)');

-- ----------------------------------------------------------------------------
-- 2) biz_user_progress
--    - 先清理重复 (user_id, card_id)：仅保留 id 最小的一条（user_id 为 NULL 的行不参与唯一约束）
--    - 将普通索引 idx_user_card 升级为唯一索引 uk_user_card
--    - 补充 (user_id, next_review_time)、(user_id, status) 复合索引
-- ----------------------------------------------------------------------------
DELETE p1 FROM `biz_user_progress` p1
    JOIN `biz_user_progress` p2
      ON p1.`user_id` = p2.`user_id`
     AND p1.`card_id` = p2.`card_id`
     AND p1.`id` > p2.`id`
WHERE p1.`user_id` IS NOT NULL;

CALL drop_index_if_exists('biz_user_progress', 'idx_user_card');
CALL add_index_if_not_exists('biz_user_progress', 'uk_user_card',
    'ALTER TABLE `biz_user_progress` ADD UNIQUE KEY `uk_user_card` (`user_id`, `card_id`)');
CALL add_index_if_not_exists('biz_user_progress', 'idx_user_review_time',
    'ALTER TABLE `biz_user_progress` ADD KEY `idx_user_review_time` (`user_id`, `next_review_time`)');
CALL add_index_if_not_exists('biz_user_progress', 'idx_user_status',
    'ALTER TABLE `biz_user_progress` ADD KEY `idx_user_status` (`user_id`, `status`)');

-- ----------------------------------------------------------------------------
-- 3) biz_study_history：补充 (user_id, create_time) 高频查询索引
-- ----------------------------------------------------------------------------
CALL add_index_if_not_exists('biz_study_history', 'idx_user_create_time',
    'ALTER TABLE `biz_study_history` ADD KEY `idx_user_create_time` (`user_id`, `create_time`)');

-- ----------------------------------------------------------------------------
-- 4) biz_card_draft：补充 (create_by, audit_status) 复合索引
-- ----------------------------------------------------------------------------
CALL add_index_if_not_exists('biz_card_draft', 'idx_creator_audit',
    'ALTER TABLE `biz_card_draft` ADD KEY `idx_creator_audit` (`create_by`, `audit_status`)');

-- ----------------------------------------------------------------------------
-- 5) biz_card_comment：补充 (user_id, is_note) 笔记查询索引
-- ----------------------------------------------------------------------------
CALL add_index_if_not_exists('biz_card_comment', 'idx_user_note',
    'ALTER TABLE `biz_card_comment` ADD KEY `idx_user_note` (`user_id`, `is_note`)');

-- ----------------------------------------------------------------------------
-- 6) biz_learning_report：补充 (user_id, report_type, period_start, period_end) 唯一约束
--    - 先清理历史重复报告，保留 id 最小的一条
-- ----------------------------------------------------------------------------
DELETE r1 FROM `biz_learning_report` r1
    JOIN `biz_learning_report` r2
      ON r1.`user_id`      = r2.`user_id`
     AND r1.`report_type`  = r2.`report_type`
     AND r1.`period_start` = r2.`period_start`
     AND r1.`period_end`   = r2.`period_end`
     AND r1.`id` > r2.`id`;

CALL add_index_if_not_exists('biz_learning_report', 'uk_user_report_period',
    'ALTER TABLE `biz_learning_report` ADD UNIQUE KEY `uk_user_report_period` (`user_id`, `report_type`, `period_start`, `period_end`)');

-- ----------------------------------------------------------------------------
-- 7) sys_role：role_key 唯一索引（先清理重复，保留 role_id 最小的一条）
-- ----------------------------------------------------------------------------
DELETE r1 FROM `sys_role` r1
    JOIN `sys_role` r2
      ON r1.`role_key` = r2.`role_key`
     AND r1.`role_id` > r2.`role_id`;

CALL add_index_if_not_exists('sys_role', 'uk_role_key',
    'ALTER TABLE `sys_role` ADD UNIQUE KEY `uk_role_key` (`role_key`)');

-- ----------------------------------------------------------------------------
-- 8) sys_oper_log：补充 oper_time 索引
-- ----------------------------------------------------------------------------
CALL add_index_if_not_exists('sys_oper_log', 'idx_oper_time',
    'ALTER TABLE `sys_oper_log` ADD KEY `idx_oper_time` (`oper_time`)');

-- ----------------------------------------------------------------------------
-- 清理 helper
-- ----------------------------------------------------------------------------
DROP PROCEDURE IF EXISTS add_index_if_not_exists;
DROP PROCEDURE IF EXISTS drop_index_if_exists;

SELECT 'Migration V_fix_constraints_and_indexes completed.' AS result;
