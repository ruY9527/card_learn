-- ============================================================
-- v1.6 深度备考内容增强 幂等迁移脚本
-- 日期: 2026-12-15
-- 内容: biz_card 扩展 chapter_id / card_type；新增 6 张业务表
-- 说明: 可重复执行。扩展列与索引通过 INFORMATION_SCHEMA 判定后动态执行。
--       MySQL 8.0+（项目基线），字符集 utf8mb4。
-- ============================================================

-- ---------- 0. 上下文 ----------
SET @v16_db = DATABASE();

-- ---------- 1. biz_card 扩展 chapter_id ----------
SET @v16_col_chapter = (
    SELECT COUNT(*) FROM INFORMATION_SCHEMA.COLUMNS
    WHERE TABLE_SCHEMA = @v16_db AND TABLE_NAME = 'biz_card' AND COLUMN_NAME = 'chapter_id'
);
SET @v16_sql = IF(@v16_col_chapter = 0,
    'ALTER TABLE biz_card ADD COLUMN chapter_id BIGINT DEFAULT NULL COMMENT ''所属章节ID(可选)'' AFTER subject_id',
    'SELECT 1'
);
PREPARE v16_stmt FROM @v16_sql;
EXECUTE v16_stmt;
DEALLOCATE PREPARE v16_stmt;

-- ---------- 2. biz_card 扩展 card_type ----------
SET @v16_col_type = (
    SELECT COUNT(*) FROM INFORMATION_SCHEMA.COLUMNS
    WHERE TABLE_SCHEMA = @v16_db AND TABLE_NAME = 'biz_card' AND COLUMN_NAME = 'card_type'
);
SET @v16_sql = IF(@v16_col_type = 0,
    'ALTER TABLE biz_card ADD COLUMN card_type VARCHAR(16) NOT NULL DEFAULT ''QA'' COMMENT ''卡片类型: QA=问答卡, CLOZE=挖空卡'' AFTER chapter_id',
    'SELECT 1'
);
PREPARE v16_stmt FROM @v16_sql;
EXECUTE v16_stmt;
DEALLOCATE PREPARE v16_stmt;

-- ---------- 3. biz_card 复合索引 ----------
SET @v16_idx = (
    SELECT COUNT(*) FROM INFORMATION_SCHEMA.STATISTICS
    WHERE TABLE_SCHEMA = @v16_db AND TABLE_NAME = 'biz_card' AND INDEX_NAME = 'idx_subject_chapter'
);
SET @v16_sql = IF(@v16_idx = 0,
    'ALTER TABLE biz_card ADD INDEX idx_subject_chapter (subject_id, chapter_id)',
    'SELECT 1'
);
PREPARE v16_stmt FROM @v16_sql;
EXECUTE v16_stmt;
DEALLOCATE PREPARE v16_stmt;

-- ---------- 4. 存量卡片回填默认类型（仅防御性，DDL 已带默认值） ----------
UPDATE biz_card SET card_type = 'QA' WHERE card_type IS NULL OR card_type = '';

-- ---------- 4.1 草稿表同步扩展（保证用户录入挖空卡可在审批后保留题型） ----------
SET @v16_draft_type = (
    SELECT COUNT(*) FROM INFORMATION_SCHEMA.COLUMNS
    WHERE TABLE_SCHEMA = @v16_db AND TABLE_NAME = 'biz_card_draft' AND COLUMN_NAME = 'card_type'
);
SET @v16_sql = IF(@v16_draft_type = 0,
    'ALTER TABLE biz_card_draft ADD COLUMN card_type VARCHAR(16) NOT NULL DEFAULT ''QA'' COMMENT ''卡片类型: QA/CLOZE'' AFTER back_content',
    'SELECT 1'
);
PREPARE v16_stmt FROM @v16_sql;
EXECUTE v16_stmt;
DEALLOCATE PREPARE v16_stmt;

SET @v16_draft_chapter = (
    SELECT COUNT(*) FROM INFORMATION_SCHEMA.COLUMNS
    WHERE TABLE_SCHEMA = @v16_db AND TABLE_NAME = 'biz_card_draft' AND COLUMN_NAME = 'chapter_id'
);
SET @v16_sql = IF(@v16_draft_chapter = 0,
    'ALTER TABLE biz_card_draft ADD COLUMN chapter_id BIGINT DEFAULT NULL COMMENT ''所属章节ID(可选)'' AFTER subject_id',
    'SELECT 1'
);
PREPARE v16_stmt FROM @v16_sql;
EXECUTE v16_stmt;
DEALLOCATE PREPARE v16_stmt;

-- ---------- 5. biz_chapter 章节目录树 ----------
CREATE TABLE IF NOT EXISTS biz_chapter (
  chapter_id BIGINT PRIMARY KEY AUTO_INCREMENT COMMENT '章节ID',
  subject_id BIGINT NOT NULL COMMENT '所属科目ID',
  parent_id BIGINT NOT NULL DEFAULT 0 COMMENT '父章节ID(0为顶级章)',
  chapter_name VARCHAR(128) NOT NULL COMMENT '章节名称',
  order_num INT NOT NULL DEFAULT 0 COMMENT '同级排序号',
  description VARCHAR(512) DEFAULT NULL COMMENT '章节考点简介',
  del_flag CHAR(1) NOT NULL DEFAULT '0' COMMENT '删除标志(0正常 2删除)',
  create_by BIGINT DEFAULT NULL,
  update_by BIGINT DEFAULT NULL,
  create_time DATETIME DEFAULT CURRENT_TIMESTAMP,
  update_time DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  INDEX idx_subject_parent_order (subject_id, parent_id, order_num)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='科目章节目录树表';

-- ---------- 6. biz_user_favorite 收藏 ----------
CREATE TABLE IF NOT EXISTS biz_user_favorite (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  user_id BIGINT NOT NULL COMMENT '用户ID',
  card_id BIGINT NOT NULL COMMENT '卡片ID',
  remark VARCHAR(255) DEFAULT NULL COMMENT '收藏备注(可选)',
  create_time DATETIME DEFAULT CURRENT_TIMESTAMP,
  UNIQUE KEY uk_user_card (user_id, card_id),
  INDEX idx_user_time (user_id, create_time)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='用户卡片收藏表';

-- ---------- 7. biz_user_deck 自定义卡组 ----------
CREATE TABLE IF NOT EXISTS biz_user_deck (
  deck_id BIGINT PRIMARY KEY AUTO_INCREMENT COMMENT '卡组ID',
  user_id BIGINT NOT NULL COMMENT '创建用户ID',
  deck_name VARCHAR(64) NOT NULL COMMENT '卡组名称',
  description VARCHAR(255) DEFAULT NULL COMMENT '卡组简介',
  cover_theme VARCHAR(32) DEFAULT 'indigo' COMMENT '封面主题色标识',
  is_public TINYINT(1) NOT NULL DEFAULT 0 COMMENT '是否公开分享(0私密 1公开)',
  share_code VARCHAR(16) DEFAULT NULL COMMENT '公开分享码(唯一)',
  clone_count INT NOT NULL DEFAULT 0 COMMENT '被克隆次数',
  del_flag CHAR(1) NOT NULL DEFAULT '0' COMMENT '删除标志(0正常 2删除)',
  create_time DATETIME DEFAULT CURRENT_TIMESTAMP,
  update_time DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  UNIQUE KEY uk_share_code (share_code),
  INDEX idx_user_id (user_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='用户自定义卡组表';

-- ---------- 8. biz_user_deck_card 卡组卡片关联 ----------
CREATE TABLE IF NOT EXISTS biz_user_deck_card (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  deck_id BIGINT NOT NULL COMMENT '卡组ID',
  card_id BIGINT NOT NULL COMMENT '卡片ID',
  sort_order INT NOT NULL DEFAULT 0 COMMENT '卡组内排序',
  create_time DATETIME DEFAULT CURRENT_TIMESTAMP,
  UNIQUE KEY uk_deck_card (deck_id, card_id),
  INDEX idx_deck_sort (deck_id, sort_order)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='用户卡组卡片关联表';

-- ---------- 9. biz_quiz_session 快测会话 ----------
CREATE TABLE IF NOT EXISTS biz_quiz_session (
  session_id BIGINT PRIMARY KEY AUTO_INCREMENT COMMENT '测验会话ID',
  user_id BIGINT NOT NULL COMMENT '用户ID',
  mode VARCHAR(24) NOT NULL COMMENT '组卷模式: WEAK_FIRST / CHAPTER / DECK / RANDOM',
  subject_id BIGINT DEFAULT NULL COMMENT '限定科目ID(可选)',
  chapter_id BIGINT DEFAULT NULL COMMENT '限定章节ID(可选)',
  deck_id BIGINT DEFAULT NULL COMMENT '限定卡组ID(可选)',
  total_count INT NOT NULL COMMENT '总题数',
  answered_count INT NOT NULL DEFAULT 0 COMMENT '已答数',
  correct_count INT NOT NULL DEFAULT 0 COMMENT '掌握数',
  fuzzy_count INT NOT NULL DEFAULT 0 COMMENT '模糊数',
  wrong_count INT NOT NULL DEFAULT 0 COMMENT '不会数',
  score INT DEFAULT NULL COMMENT '综合得分(0-100)',
  time_limit_sec INT DEFAULT NULL COMMENT '限时秒数(NULL为不限时)',
  time_spent_sec INT NOT NULL DEFAULT 0 COMMENT '总耗时秒数',
  status VARCHAR(16) NOT NULL DEFAULT 'IN_PROGRESS' COMMENT 'IN_PROGRESS / COMPLETED / ABANDONED',
  start_time DATETIME DEFAULT CURRENT_TIMESTAMP,
  finish_time DATETIME DEFAULT NULL,
  INDEX idx_user_status_time (user_id, status, start_time)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='冲刺模拟快测会话表';

-- ---------- 10. biz_quiz_item 快测题目明细 ----------
CREATE TABLE IF NOT EXISTS biz_quiz_item (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  session_id BIGINT NOT NULL COMMENT '测验会话ID',
  card_id BIGINT NOT NULL COMMENT '卡片ID',
  seq_no INT NOT NULL COMMENT '题号(1..N)',
  result_status TINYINT DEFAULT NULL COMMENT '自评结果: 0不会 1模糊 2掌握',
  time_spent_sec INT NOT NULL DEFAULT 0 COMMENT '单题耗时秒数',
  answered_time DATETIME DEFAULT NULL COMMENT '作答时间',
  UNIQUE KEY uk_session_seq (session_id, seq_no),
  INDEX idx_session_card (session_id, card_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='冲刺模拟快测题目明细表';

-- ============================================================
-- 迁移完成：重复执行不会产生列重复或建表错误。
-- ============================================================
