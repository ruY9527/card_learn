-- ============================================================
-- v6.8 管理后台全模块治理与学习端配置中心 幂等迁移脚本
-- 日期: 2026-12-30
-- 内容:
--   1. 将 sys_config.config_value 扩容为 TEXT 以支持结构化 JSON 配置
--   2. 补齐 7 个既有后台页 + 3 个新增治理页的 sys_menu 并授权给 admin / system_admin
-- ============================================================

ALTER TABLE `sys_config` MODIFY COLUMN `config_value` TEXT NOT NULL COMMENT '配置值';

-- 1. 内容管理子菜单补齐
INSERT INTO `sys_menu` (`menu_name`, `parent_id`, `order_num`, `path`, `component`, `perms`, `menu_type`, `icon`, `hidden`)
SELECT '章节管理', p.menu_id, 5, 'chapter', 'views/content/chapter/index.vue', 'content:chapter', 'C', 'Collection', '0'
FROM `sys_menu` p WHERE p.menu_name = '内容管理' AND p.menu_type = 'M'
  AND NOT EXISTS (SELECT 1 FROM (SELECT menu_id FROM `sys_menu` WHERE component = 'views/content/chapter/index.vue') t)
LIMIT 1;

INSERT INTO `sys_menu` (`menu_name`, `parent_id`, `order_num`, `path`, `component`, `perms`, `menu_type`, `icon`, `hidden`)
SELECT '教材抽卡流水线', p.menu_id, 6, 'pipeline', 'views/content/pipeline/index.vue', 'content:pipeline', 'C', 'Upload', '0'
FROM `sys_menu` p WHERE p.menu_name = '内容管理' AND p.menu_type = 'M'
  AND NOT EXISTS (SELECT 1 FROM (SELECT menu_id FROM `sys_menu` WHERE component = 'views/content/pipeline/index.vue') t)
LIMIT 1;

INSERT INTO `sys_menu` (`menu_name`, `parent_id`, `order_num`, `path`, `component`, `perms`, `menu_type`, `icon`, `hidden`)
SELECT '导入导出中心', p.menu_id, 7, 'transfer', 'views/content/transfer/index.vue', 'content:transfer', 'C', 'FolderOpened', '0'
FROM `sys_menu` p WHERE p.menu_name = '内容管理' AND p.menu_type = 'M'
  AND NOT EXISTS (SELECT 1 FROM (SELECT menu_id FROM `sys_menu` WHERE component = 'views/content/transfer/index.vue') t)
LIMIT 1;

INSERT INTO `sys_menu` (`menu_name`, `parent_id`, `order_num`, `path`, `component`, `perms`, `menu_type`, `icon`, `hidden`)
SELECT '题库健康度巡检', p.menu_id, 8, 'quality', 'views/content/quality/index.vue', 'content:quality', 'C', 'Finished', '0'
FROM `sys_menu` p WHERE p.menu_name = '内容管理' AND p.menu_type = 'M'
  AND NOT EXISTS (SELECT 1 FROM (SELECT menu_id FROM `sys_menu` WHERE component = 'views/content/quality/index.vue') t)
LIMIT 1;

INSERT INTO `sys_menu` (`menu_name`, `parent_id`, `order_num`, `path`, `component`, `perms`, `menu_type`, `icon`, `hidden`)
SELECT '真题试卷管理', p.menu_id, 9, 'exam', 'views/content/exam/index.vue', 'content:exam', 'C', 'Document', '0'
FROM `sys_menu` p WHERE p.menu_name = '内容管理' AND p.menu_type = 'M'
  AND NOT EXISTS (SELECT 1 FROM (SELECT menu_id FROM `sys_menu` WHERE component = 'views/content/exam/index.vue') t)
LIMIT 1;

INSERT INTO `sys_menu` (`menu_name`, `parent_id`, `order_num`, `path`, `component`, `perms`, `menu_type`, `icon`, `hidden`)
SELECT '知识图谱管理', p.menu_id, 10, 'graph', 'views/content/graph/index.vue', 'content:graph', 'C', 'Share', '0'
FROM `sys_menu` p WHERE p.menu_name = '内容管理' AND p.menu_type = 'M'
  AND NOT EXISTS (SELECT 1 FROM (SELECT menu_id FROM `sys_menu` WHERE component = 'views/content/graph/index.vue') t)
LIMIT 1;

-- 2. 用户反馈 / 社区治理子菜单补齐
INSERT INTO `sys_menu` (`menu_name`, `parent_id`, `order_num`, `path`, `component`, `perms`, `menu_type`, `icon`, `hidden`)
SELECT '共创审核与激励', p.menu_id, 5, 'contribution', 'views/feedback/contribution/index.vue', 'feedback:contribution', 'C', 'CircleCheck', '0'
FROM `sys_menu` p WHERE p.menu_name = '用户反馈' AND p.menu_type = 'M'
  AND NOT EXISTS (SELECT 1 FROM (SELECT menu_id FROM `sys_menu` WHERE component = 'views/feedback/contribution/index.vue') t)
LIMIT 1;

INSERT INTO `sys_menu` (`menu_name`, `parent_id`, `order_num`, `path`, `component`, `perms`, `menu_type`, `icon`, `hidden`)
SELECT '广场与自习室', p.menu_id, 6, 'community', 'views/community/index.vue', 'community:manage', 'C', 'Connection', '0'
FROM `sys_menu` p WHERE p.menu_name = '用户反馈' AND p.menu_type = 'M'
  AND NOT EXISTS (SELECT 1 FROM (SELECT menu_id FROM `sys_menu` WHERE component = 'views/community/index.vue') t)
LIMIT 1;

-- 3. 数据统计子菜单补齐
INSERT INTO `sys_menu` (`menu_name`, `parent_id`, `order_num`, `path`, `component`, `perms`, `menu_type`, `icon`, `hidden`)
SELECT '运营可观测总览', p.menu_id, 5, 'ops', 'views/stats/ops/index.vue', 'stats:ops', 'C', 'Monitor', '0'
FROM `sys_menu` p WHERE p.menu_name = '数据统计' AND p.menu_type = 'M'
  AND NOT EXISTS (SELECT 1 FROM (SELECT menu_id FROM `sys_menu` WHERE component = 'views/stats/ops/index.vue') t)
LIMIT 1;

-- 4. 系统管理子菜单补齐
INSERT INTO `sys_menu` (`menu_name`, `parent_id`, `order_num`, `path`, `component`, `perms`, `menu_type`, `icon`, `hidden`)
SELECT '学习端配置中心', p.menu_id, 8, 'system/learn-config', 'views/system/learn-config/index.vue', 'system:learn-config', 'C', 'Tools', '0'
FROM `sys_menu` p WHERE p.menu_name = '系统管理' AND p.menu_type = 'M'
  AND NOT EXISTS (SELECT 1 FROM (SELECT menu_id FROM `sys_menu` WHERE component = 'views/system/learn-config/index.vue') t)
LIMIT 1;

-- 5. 幂等授权给 admin 与 system_admin
INSERT INTO `sys_role_menu` (`role_id`, `menu_id`)
SELECT r.role_id, m.menu_id
FROM `sys_role` r
JOIN `sys_menu` m ON m.component IN (
  'views/content/chapter/index.vue',
  'views/content/pipeline/index.vue',
  'views/content/transfer/index.vue',
  'views/content/quality/index.vue',
  'views/content/exam/index.vue',
  'views/content/graph/index.vue',
  'views/feedback/contribution/index.vue',
  'views/community/index.vue',
  'views/stats/ops/index.vue',
  'views/system/learn-config/index.vue'
)
WHERE r.role_key IN ('admin', 'system_admin')
  AND NOT EXISTS (
    SELECT 1 FROM (SELECT role_id, menu_id FROM `sys_role_menu`) rm
    WHERE rm.role_id = r.role_id AND rm.menu_id = m.menu_id
  );
