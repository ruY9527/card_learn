-- ============================================================================
-- Card Learn v7.2 Migration: 独立题目资产库、题源体系与「题 ↔ 卡」双向多对多关联
-- 日期: 2026-12-30
-- 说明:
--   1. 新增 7 张核心表（全部 IF NOT EXISTS，支持安全重复执行）：
--      - biz_question_source      : 题源主表（统考真题/院校真题/教材/教辅/模拟卷/变式/原创）
--      - biz_question_material    : 材料/案例题干表（支撑 308 病例分析与 408 综合大题）
--      - biz_question             : 独立题库主表（含母题变式、精确出处、去重指纹与全站统计）
--      - biz_question_card_rel    : 题卡 M:N 语义关联表（核心主考/辅助/前置/选项干扰项 + 审核流）
--      - biz_exam_paper_question  : 试卷-题目编排中间表（解耦一题多卷复用）
--      - biz_question_attempt     : 独立单题刷题作答流水表（随堂练/题库刷题/错题重练/模考）
--      - biz_user_question_stat   : 用户×题目聚合统计与错题/收藏/笔记表
--   2. 幂等回填既有 biz_exam_question 存量题目（如有）到统一题库与题卡关联表。
--   3. 幂等注入后台「统一题库与题源」菜单并授权 admin / system_admin。
-- ============================================================================

SET NAMES utf8mb4;

-- 1. 题源主表
CREATE TABLE IF NOT EXISTS biz_question_source (
  source_id BIGINT PRIMARY KEY AUTO_INCREMENT COMMENT '题源ID',
  source_type VARCHAR(24) NOT NULL DEFAULT 'UNIFIED_EXAM' COMMENT 'UNIFIED_EXAM/SCHOOL_EXAM/TEXTBOOK/WORKBOOK/MOCK_PAPER/AI_VARIANT/USER_CUSTOM',
  stage_code VARCHAR(24) NOT NULL DEFAULT 'POSTGRAD' COMMENT '学段编码',
  subject_id BIGINT DEFAULT NULL COMMENT '归属科目ID(NULL或0表示综合源如408/308)',
  source_name VARCHAR(160) NOT NULL COMMENT '标准题源名称',
  exam_year INT DEFAULT NULL COMMENT '年份(如2024)',
  organization VARCHAR(120) DEFAULT NULL COMMENT '命题机构/院校/出版社',
  edition_or_region VARCHAR(64) DEFAULT NULL COMMENT '版本/卷别/地区',
  authority_level TINYINT NOT NULL DEFAULT 3 COMMENT '权威度1-5(统考真题5,院校/教材4,教辅3,模拟2,变式/自建1)',
  reference_url VARCHAR(512) DEFAULT NULL COMMENT '官方或公开参考链接',
  description VARCHAR(500) DEFAULT NULL COMMENT '题源简介说明',
  visibility VARCHAR(16) NOT NULL DEFAULT 'PUBLIC' COMMENT 'PUBLIC/PRIVATE',
  status CHAR(1) NOT NULL DEFAULT '0' COMMENT '0正常 1停用',
  del_flag CHAR(1) NOT NULL DEFAULT '0' COMMENT '0正常 2删除',
  create_by BIGINT DEFAULT NULL COMMENT '创建人ID',
  create_time DATETIME DEFAULT CURRENT_TIMESTAMP,
  update_time DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  UNIQUE KEY uk_source_name_year (source_name, exam_year, del_flag),
  INDEX idx_source_type_subject (source_type, subject_id, del_flag),
  INDEX idx_source_year (exam_year)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='题目来源主表(v7.2)';

-- 2. 材料/案例题干表
CREATE TABLE IF NOT EXISTS biz_question_material (
  material_id BIGINT PRIMARY KEY AUTO_INCREMENT COMMENT '材料ID',
  subject_id BIGINT NOT NULL COMMENT '科目ID',
  source_id BIGINT DEFAULT NULL COMMENT '关联题源ID',
  title VARCHAR(160) NOT NULL COMMENT '材料/案例标题',
  material_type VARCHAR(24) NOT NULL DEFAULT 'SYSTEM_SCENARIO' COMMENT 'CLINICAL_CASE/CODE_SNIPPET/READING/SYSTEM_SCENARIO',
  material_content LONGTEXT NOT NULL COMMENT '共享材料正文(Markdown/LaTeX)',
  del_flag CHAR(1) NOT NULL DEFAULT '0' COMMENT '0正常 2删除',
  create_by BIGINT DEFAULT NULL,
  create_time DATETIME DEFAULT CURRENT_TIMESTAMP,
  update_time DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  INDEX idx_material_subject (subject_id, del_flag),
  INDEX idx_material_source (source_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='材料与案例分析共享题干表(v7.2)';

-- 3. 独立题库主表
CREATE TABLE IF NOT EXISTS biz_question (
  question_id BIGINT PRIMARY KEY AUTO_INCREMENT COMMENT '题目ID',
  subject_id BIGINT NOT NULL COMMENT '科目ID',
  chapter_id BIGINT DEFAULT NULL COMMENT '章节ID',
  stage_code VARCHAR(24) NOT NULL DEFAULT 'POSTGRAD' COMMENT '学段编码',
  question_type VARCHAR(20) NOT NULL DEFAULT 'SINGLE' COMMENT 'SINGLE/MULTIPLE/JUDGE/FILL_BLANK/ESSAY/CODE/CASE_SUB',
  source_id BIGINT DEFAULT NULL COMMENT '关联题源ID',
  source_year INT DEFAULT NULL COMMENT '冗余年份便于高效检索',
  source_detail VARCHAR(160) DEFAULT NULL COMMENT '精确出处位置(如第14题/P128习题5)',
  original_question_no VARCHAR(32) DEFAULT NULL COMMENT '原卷题号',
  source_url VARCHAR(512) DEFAULT NULL COMMENT '原题讲解/出处外链',
  material_id BIGINT DEFAULT NULL COMMENT '所属材料/案例ID',
  parent_question_id BIGINT DEFAULT NULL COMMENT '母题ID(变式题指向原题)',
  variation_type VARCHAR(24) NOT NULL DEFAULT 'ORIGINAL' COMMENT 'ORIGINAL/NUMERICAL_CHANGE/CONDITION_TWIST/REVERSE_ASK',
  stem TEXT NOT NULL COMMENT '题干(Markdown/LaTeX)',
  options_json TEXT DEFAULT NULL COMMENT '客观题选项JSON数组',
  answer TEXT NOT NULL COMMENT '标准答案',
  analysis LONGTEXT DEFAULT NULL COMMENT '标准解析(Markdown/LaTeX)',
  scoring_rubric_json TEXT DEFAULT NULL COMMENT '主观题采分点JSON',
  difficulty_level TINYINT NOT NULL DEFAULT 3 COMMENT '难度1-5',
  exam_frequency INT NOT NULL DEFAULT 1 COMMENT '考频/热度分',
  content_hash CHAR(64) DEFAULT NULL COMMENT '题干规范化SHA-256去重指纹',
  attempt_count INT NOT NULL DEFAULT 0 COMMENT '全站累计作答次数',
  correct_count INT NOT NULL DEFAULT 0 COMMENT '全站累计答对次数',
  accuracy_rate DECIMAL(5,2) NOT NULL DEFAULT 0.00 COMMENT '全站正确率(%)',
  scope VARCHAR(16) NOT NULL DEFAULT 'PUBLIC' COMMENT 'PUBLIC/PRIVATE',
  audit_status VARCHAR(16) NOT NULL DEFAULT 'APPROVED' COMMENT 'APPROVED/PENDING/REJECTED',
  status CHAR(1) NOT NULL DEFAULT '0' COMMENT '0启用 1下架',
  legacy_exam_question_id BIGINT DEFAULT NULL COMMENT '兼容旧biz_exam_question的来源ID',
  del_flag CHAR(1) NOT NULL DEFAULT '0' COMMENT '0正常 2删除',
  create_by BIGINT DEFAULT NULL,
  create_time DATETIME DEFAULT CURRENT_TIMESTAMP,
  update_time DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  INDEX idx_q_subject_type (subject_id, question_type, del_flag),
  INDEX idx_q_source_year (source_id, source_year, del_flag),
  INDEX idx_q_chapter (chapter_id),
  INDEX idx_q_material (material_id),
  INDEX idx_q_parent (parent_question_id),
  INDEX idx_q_hash (content_hash),
  UNIQUE KEY uk_legacy_exam_q (legacy_exam_question_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='统一独立题库主表(v7.2)';

-- 4. 题卡双向多对多语义关联表
CREATE TABLE IF NOT EXISTS biz_question_card_rel (
  rel_id BIGINT PRIMARY KEY AUTO_INCREMENT COMMENT '关联ID',
  question_id BIGINT NOT NULL COMMENT '题目ID',
  card_id BIGINT NOT NULL COMMENT '知识卡片ID',
  relation_role VARCHAR(24) NOT NULL DEFAULT 'PRIMARY' COMMENT 'PRIMARY/SECONDARY/PREREQUISITE/DISTRACTOR',
  option_key VARCHAR(16) DEFAULT NULL COMMENT '可选绑定选项位(如A/B/C/D)',
  weight DECIMAL(4,3) NOT NULL DEFAULT 0.850 COMMENT '关联强度0-1',
  relation_note VARCHAR(255) DEFAULT NULL COMMENT '关联说明(如选项陷阱或考点映射说明)',
  link_source VARCHAR(24) NOT NULL DEFAULT 'MANUAL' COMMENT 'MANUAL/AI_MATCH/WRONG_TO_CARD/IMPORT',
  audit_status VARCHAR(16) NOT NULL DEFAULT 'APPROVED' COMMENT 'APPROVED/PENDING/REJECTED',
  sort_order INT NOT NULL DEFAULT 0 COMMENT '展示顺序',
  create_by BIGINT DEFAULT NULL,
  create_time DATETIME DEFAULT CURRENT_TIMESTAMP,
  update_time DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  UNIQUE KEY uk_q_c_role (question_id, card_id, relation_role),
  INDEX idx_card_approved (card_id, audit_status, relation_role),
  INDEX idx_question_approved (question_id, audit_status, sort_order)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='题目与知识卡片多对多语义关联表(v7.2)';

-- 5. 试卷-题目编排中间表
CREATE TABLE IF NOT EXISTS biz_exam_paper_question (
  id BIGINT PRIMARY KEY AUTO_INCREMENT COMMENT '主键',
  paper_id BIGINT NOT NULL COMMENT '试卷ID',
  question_id BIGINT NOT NULL COMMENT '题目ID',
  question_no INT NOT NULL DEFAULT 1 COMMENT '卷内题号',
  score DECIMAL(5,2) NOT NULL DEFAULT 2.00 COMMENT '卷内分值',
  section_title VARCHAR(80) DEFAULT NULL COMMENT '大题分组标题',
  create_time DATETIME DEFAULT CURRENT_TIMESTAMP,
  UNIQUE KEY uk_paper_question (paper_id, question_id),
  INDEX idx_paper_no (paper_id, question_no)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='试卷与独立题库编排关系表(v7.2)';

-- 6. 独立单题作答流水表
CREATE TABLE IF NOT EXISTS biz_question_attempt (
  attempt_id BIGINT PRIMARY KEY AUTO_INCREMENT COMMENT '作答记录ID',
  user_id BIGINT NOT NULL COMMENT '用户ID',
  question_id BIGINT NOT NULL COMMENT '题目ID',
  source_card_id BIGINT DEFAULT NULL COMMENT '若由刷卡页随堂练触发，记录来源卡片ID',
  practice_scene VARCHAR(24) NOT NULL DEFAULT 'BANK_DRILL' COMMENT 'CARD_PRACTICE/BANK_DRILL/WRONG_RETRY/EXAM_PAPER',
  user_answer TEXT DEFAULT NULL COMMENT '用户作答内容',
  is_correct TINYINT NOT NULL DEFAULT 0 COMMENT '1答对 0答错',
  spent_seconds INT NOT NULL DEFAULT 0 COMMENT '答题耗时(秒)',
  mistake_reason_tag VARCHAR(40) DEFAULT NULL COMMENT '错因标签(概念混淆/计算失误/审题遗漏/记忆盲区)',
  create_time DATETIME DEFAULT CURRENT_TIMESTAMP,
  INDEX idx_qa_user_time (user_id, create_time),
  INDEX idx_qa_user_q (user_id, question_id, create_time)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='独立单题刷题作答流水表(v7.2)';

-- 7. 用户×题目聚合统计与错题/收藏表
CREATE TABLE IF NOT EXISTS biz_user_question_stat (
  stat_id BIGINT PRIMARY KEY AUTO_INCREMENT COMMENT '主键',
  user_id BIGINT NOT NULL COMMENT '用户ID',
  question_id BIGINT NOT NULL COMMENT '题目ID',
  attempt_count INT NOT NULL DEFAULT 0 COMMENT '累计作答次数',
  correct_count INT NOT NULL DEFAULT 0 COMMENT '累计答对次数',
  wrong_count INT NOT NULL DEFAULT 0 COMMENT '累计答错次数',
  last_is_correct TINYINT DEFAULT NULL COMMENT '最近一次正误(1对0错)',
  last_user_answer TEXT DEFAULT NULL COMMENT '最近一次作答内容',
  last_mistake_reason VARCHAR(40) DEFAULT NULL COMMENT '最近一次错因标签',
  favorited TINYINT NOT NULL DEFAULT 0 COMMENT '是否收藏(1是0否)',
  personal_note TEXT DEFAULT NULL COMMENT '个人题解反思笔记',
  next_retry_at DATETIME DEFAULT NULL COMMENT '错题建议下次重练时间',
  last_attempt_at DATETIME DEFAULT NULL COMMENT '最近一次作答时间',
  create_time DATETIME DEFAULT CURRENT_TIMESTAMP,
  update_time DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  UNIQUE KEY uk_user_question (user_id, question_id),
  INDEX idx_uqs_wrong (user_id, wrong_count, last_is_correct),
  INDEX idx_uqs_fav (user_id, favorited)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='用户题目聚合统计与错题本状态表(v7.2)';

-- 8. 兼容迁移：若旧 biz_exam_question 已有存量题目，幂等同步到独立题库与题卡关联表
INSERT INTO biz_question_source (source_type, stage_code, subject_id, source_name, exam_year, authority_level, visibility)
SELECT
  CASE p.paper_type WHEN 'REAL_EXAM' THEN 'UNIFIED_EXAM' WHEN 'MOCK' THEN 'MOCK_PAPER' ELSE 'WORKBOOK' END,
  'POSTGRAD',
  p.subject_id,
  p.title,
  p.exam_year,
  CASE p.paper_type WHEN 'REAL_EXAM' THEN 5 WHEN 'MOCK' THEN 3 ELSE 3 END,
  'PUBLIC'
FROM biz_exam_paper p
WHERE NOT EXISTS (
  SELECT 1 FROM biz_question_source s
  WHERE s.source_name = p.title AND COALESCE(s.exam_year, -1) = COALESCE(p.exam_year, -1) AND s.del_flag = '0'
);

INSERT INTO biz_question (
  subject_id, chapter_id, stage_code, question_type, source_id, source_year,
  source_detail, original_question_no, stem, options_json, answer, analysis,
  difficulty_level, content_hash, scope, audit_status, status, legacy_exam_question_id
)
SELECT
  q.subject_id,
  q.chapter_id,
  'POSTGRAD',
  q.question_type,
  s.source_id,
  p.exam_year,
  CONCAT(p.title, ' 第', q.question_no, '题'),
  CAST(q.question_no AS CHAR),
  q.stem,
  q.options_json,
  q.answer,
  q.analysis,
  q.difficulty_level,
  SHA2(CONCAT(q.subject_id, '|', TRIM(q.stem)), 256),
  'PUBLIC',
  'APPROVED',
  '0',
  q.question_id
FROM biz_exam_question q
JOIN biz_exam_paper p ON q.paper_id = p.paper_id
LEFT JOIN biz_question_source s ON s.source_name = p.title AND COALESCE(s.exam_year, -1) = COALESCE(p.exam_year, -1) AND s.del_flag = '0'
WHERE NOT EXISTS (
  SELECT 1 FROM biz_question bq WHERE bq.legacy_exam_question_id = q.question_id
);

INSERT INTO biz_exam_paper_question (paper_id, question_id, question_no, score)
SELECT q.paper_id, bq.question_id, q.question_no, q.score
FROM biz_exam_question q
JOIN biz_question bq ON bq.legacy_exam_question_id = q.question_id
WHERE NOT EXISTS (
  SELECT 1 FROM biz_exam_paper_question pq WHERE pq.paper_id = q.paper_id AND pq.question_id = bq.question_id
);

INSERT INTO biz_question_card_rel (question_id, card_id, relation_role, weight, link_source, audit_status, sort_order)
SELECT bq.question_id, q.related_card_id, 'PRIMARY', 0.900, 'IMPORT', 'APPROVED', 1
FROM biz_exam_question q
JOIN biz_question bq ON bq.legacy_exam_question_id = q.question_id
WHERE q.related_card_id IS NOT NULL
  AND EXISTS (SELECT 1 FROM biz_card c WHERE c.card_id = q.related_card_id AND c.del_flag = '0')
  AND NOT EXISTS (
    SELECT 1 FROM biz_question_card_rel rel
    WHERE rel.question_id = bq.question_id AND rel.card_id = q.related_card_id AND rel.relation_role = 'PRIMARY'
  );

-- 9. 幂等补齐管理后台「统一题库与题源」菜单并授权 admin / system_admin
INSERT INTO `sys_menu` (`menu_name`, `parent_id`, `order_num`, `path`, `component`, `perms`, `menu_type`, `icon`, `hidden`)
SELECT '统一题库与题源', p.menu_id, 11, 'question-bank', 'views/content/question-bank/index.vue', 'content:question-bank', 'C', 'Tickets', '0'
FROM `sys_menu` p WHERE p.menu_name = '内容管理' AND p.menu_type = 'M'
  AND NOT EXISTS (SELECT 1 FROM (SELECT menu_id FROM `sys_menu` WHERE component = 'views/content/question-bank/index.vue') t)
LIMIT 1;

INSERT INTO `sys_role_menu` (`role_id`, `menu_id`)
SELECT r.role_id, m.menu_id
FROM `sys_role` r
JOIN `sys_menu` m ON m.component = 'views/content/question-bank/index.vue'
WHERE r.role_key IN ('admin', 'system_admin')
  AND NOT EXISTS (
    SELECT 1 FROM `sys_role_menu` rm WHERE rm.role_id = r.role_id AND rm.menu_id = m.menu_id
  );
