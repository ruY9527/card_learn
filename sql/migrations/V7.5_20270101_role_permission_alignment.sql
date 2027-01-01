-- ============================================================================
-- V7.5_20270101_role_permission_alignment.sql
-- 幂等脚本：对齐 content_editor / reviewer / data_analyst 三个角色的菜单权限，
-- 与 SecurityConfig.java 中的角色接口矩阵保持严格一致。
-- ============================================================================

-- 1. 确保首页看板对后台三个职能角色均可见
INSERT INTO `sys_role_menu` (`role_id`, `menu_id`)
SELECT r.role_id, m.menu_id
FROM `sys_role` r
JOIN `sys_menu` m ON m.component IN ('views/dashboard/index.vue')
WHERE r.role_key IN ('content_editor', 'reviewer', 'data_analyst')
  AND NOT EXISTS (
    SELECT 1 FROM (SELECT role_id, menu_id FROM `sys_role_menu`) rm
    WHERE rm.role_id = r.role_id AND rm.menu_id = m.menu_id
  );

-- 2. 内容编辑员（content_editor）：内容管理父目录 + 全部内容生产与编排菜单
INSERT INTO `sys_role_menu` (`role_id`, `menu_id`)
SELECT r.role_id, m.menu_id
FROM `sys_role` r
JOIN `sys_menu` m ON (
  (m.menu_name = '内容管理' AND m.menu_type = 'M')
  OR m.component IN (
    'views/content/major/index.vue',
    'views/content/subject/index.vue',
    'views/content/card/index.vue',
    'views/content/tag/index.vue',
    'views/content/chapter/index.vue',
    'views/content/pipeline/index.vue',
    'views/content/transfer/index.vue',
    'views/content/quality/index.vue',
    'views/content/exam/index.vue',
    'views/content/graph/index.vue',
    'views/content/question-bank/index.vue'
  )
)
WHERE r.role_key = 'content_editor'
  AND NOT EXISTS (
    SELECT 1 FROM (SELECT role_id, menu_id FROM `sys_role_menu`) rm
    WHERE rm.role_id = r.role_id AND rm.menu_id = m.menu_id
  );

-- 3. 审核员（reviewer）：用户反馈父目录 + 审批/评论/反馈/贡献/社区治理菜单
INSERT INTO `sys_role_menu` (`role_id`, `menu_id`)
SELECT r.role_id, m.menu_id
FROM `sys_role` r
JOIN `sys_menu` m ON (
  (m.menu_name = '用户反馈' AND m.menu_type = 'M')
  OR m.component IN (
    'views/feedback/index.vue',
    'views/feedback/card-audit/index.vue',
    'views/feedback/contribution/index.vue',
    'views/comment/index.vue',
    'views/note/index.vue',
    'views/community/index.vue'
  )
)
WHERE r.role_key = 'reviewer'
  AND NOT EXISTS (
    SELECT 1 FROM (SELECT role_id, menu_id FROM `sys_role_menu`) rm
    WHERE rm.role_id = r.role_id AND rm.menu_id = m.menu_id
  );

-- 4. 数据分析师（data_analyst）：数据统计父目录 + 全部只读统计与运维可观测菜单
INSERT INTO `sys_role_menu` (`role_id`, `menu_id`)
SELECT r.role_id, m.menu_id
FROM `sys_role` r
JOIN `sys_menu` m ON (
  (m.menu_name = '数据统计' AND m.menu_type = 'M')
  OR m.component IN (
    'views/stats/learning/index.vue',
    'views/stats/study-history/index.vue',
    'views/stats/review-plan/index.vue',
    'views/stats/ops/index.vue'
  )
)
WHERE r.role_key = 'data_analyst'
  AND NOT EXISTS (
    SELECT 1 FROM (SELECT role_id, menu_id FROM `sys_role_menu`) rm
    WHERE rm.role_id = r.role_id AND rm.menu_id = m.menu_id
  );
