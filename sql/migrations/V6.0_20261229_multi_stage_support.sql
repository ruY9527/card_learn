-- v6.0 全学段学习平台底座增量迁移（幂等，MySQL 8.0）
-- 支持学段：MIDDLE(初中) / HIGH(高中) / COLLEGE(大学) / POSTGRAD(考研) / CERT(考证) / GENERAL(通用)

SET @col_exists := (
  SELECT COUNT(*) FROM information_schema.COLUMNS
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'biz_major' AND COLUMN_NAME = 'stage_code'
);
SET @sql_add_stage := IF(
  @col_exists = 0,
  'ALTER TABLE biz_major ADD COLUMN stage_code VARCHAR(32) NOT NULL DEFAULT ''POSTGRAD'' COMMENT ''学段编码(MIDDLE/HIGH/COLLEGE/POSTGRAD/CERT/GENERAL)'' AFTER major_name, ADD COLUMN stage_name VARCHAR(32) NOT NULL DEFAULT ''考研备考'' COMMENT ''学段名称'' AFTER stage_code, ADD COLUMN sort_order INT NOT NULL DEFAULT 100 COMMENT ''排序号(越小越靠前)'' AFTER stage_name, ADD INDEX idx_stage_code (stage_code)',
  'SELECT ''stage columns already exist'' AS noop'
);
PREPARE stmt FROM @sql_add_stage;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

-- 存量专业归入考研备考
UPDATE biz_major SET stage_code = 'POSTGRAD', stage_name = '考研备考', sort_order = 10 WHERE major_id = 1;
UPDATE biz_major SET stage_code = 'POSTGRAD', stage_name = '考研备考', sort_order = 20 WHERE major_id = 2;

-- 幂等初始化首批跨学段示范方向
INSERT INTO biz_major (major_name, stage_code, stage_name, sort_order, description, status)
SELECT '初中数理化精要', 'MIDDLE', '初中学习', 10, '覆盖中考数学、物理、化学核心公式与高频易错概念', '0'
WHERE NOT EXISTS (SELECT 1 FROM biz_major WHERE major_name = '初中数理化精要');

INSERT INTO biz_major (major_name, stage_code, stage_name, sort_order, description, status)
SELECT '高中物理化学核心', 'HIGH', '高中学习', 10, '覆盖高考物理与化学核心定律、公式及解题要点', '0'
WHERE NOT EXISTS (SELECT 1 FROM biz_major WHERE major_name = '高中物理化学核心');

INSERT INTO biz_major (major_name, stage_code, stage_name, sort_order, description, status)
SELECT '大学英语四六级高频', 'COLLEGE', '大学学习', 10, '覆盖 CET-4/6 核心语法、高频词汇辨析与写作句型', '0'
WHERE NOT EXISTS (SELECT 1 FROM biz_major WHERE major_name = '大学英语四六级高频');

INSERT INTO biz_major (major_name, stage_code, stage_name, sort_order, description, status)
SELECT '高等数学基础', 'COLLEGE', '大学学习', 20, '覆盖极限、导数、微分、积分与级数核心定理及公式', '0'
WHERE NOT EXISTS (SELECT 1 FROM biz_major WHERE major_name = '高等数学基础');

-- 幂等初始化 v6.0 跨学段示范科目（与 sql/json/stages/*.json 的 subject_id 严格对齐）
INSERT INTO biz_subject (subject_id, major_id, subject_name, order_num)
SELECT 101, major_id, '初中数学', 1 FROM biz_major WHERE major_name = '初中数理化精要'
  AND NOT EXISTS (SELECT 1 FROM biz_subject WHERE subject_id = 101);
INSERT INTO biz_subject (subject_id, major_id, subject_name, order_num)
SELECT 102, major_id, '初中物理', 2 FROM biz_major WHERE major_name = '初中数理化精要'
  AND NOT EXISTS (SELECT 1 FROM biz_subject WHERE subject_id = 102);
INSERT INTO biz_subject (subject_id, major_id, subject_name, order_num)
SELECT 103, major_id, '初中化学', 3 FROM biz_major WHERE major_name = '初中数理化精要'
  AND NOT EXISTS (SELECT 1 FROM biz_subject WHERE subject_id = 103);
INSERT INTO biz_subject (subject_id, major_id, subject_name, order_num)
SELECT 201, major_id, '高中物理', 1 FROM biz_major WHERE major_name = '高中物理化学核心'
  AND NOT EXISTS (SELECT 1 FROM biz_subject WHERE subject_id = 201);
INSERT INTO biz_subject (subject_id, major_id, subject_name, order_num)
SELECT 202, major_id, '高中化学', 2 FROM biz_major WHERE major_name = '高中物理化学核心'
  AND NOT EXISTS (SELECT 1 FROM biz_subject WHERE subject_id = 202);
INSERT INTO biz_subject (subject_id, major_id, subject_name, order_num)
SELECT 301, major_id, '大学英语四六级', 1 FROM biz_major WHERE major_name = '大学英语四六级高频'
  AND NOT EXISTS (SELECT 1 FROM biz_subject WHERE subject_id = 301);
INSERT INTO biz_subject (subject_id, major_id, subject_name, order_num)
SELECT 302, major_id, '高等数学', 1 FROM biz_major WHERE major_name = '高等数学基础'
  AND NOT EXISTS (SELECT 1 FROM biz_subject WHERE subject_id = 302);
