-- ============================================================================
-- v2.0 幂等数据库迁移脚本：真题模考、知识图谱与 RAG 伴学增强
-- 创建日期：2026-12-19
-- ============================================================================

DROP PROCEDURE IF EXISTS sp_v20_add_column_if_missing;
DELIMITER $$
CREATE PROCEDURE sp_v20_add_column_if_missing(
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

-- 1. biz_user_learning_profile 幂等扩展个性化 FSRS 校准字段
CALL sp_v20_add_column_if_missing('biz_user_learning_profile', 'fsrs_custom_weights_json', 'fsrs_custom_weights_json VARCHAR(512) DEFAULT NULL COMMENT ''个性化FSRS权重JSON(NULL使用默认17维权重)''');
CALL sp_v20_add_column_if_missing('biz_user_learning_profile', 'fsrs_calibrated_at', 'fsrs_calibrated_at DATETIME DEFAULT NULL COMMENT ''上次FSRS参数校准时间''');

DROP PROCEDURE IF EXISTS sp_v20_add_column_if_missing;

-- 2. sys_config 幂等新增 RAG 与 Embedding 默认配置
INSERT IGNORE INTO sys_config (config_key, config_value, config_name, config_group, remark)
VALUES
  ('ai.embedding.enabled', 'false', '是否启用外部向量模型', 'ai', '默认false，自动降级为纯Java词法TF-IDF检索'),
  ('ai.embedding.model', 'text-embedding-3-small', 'Embedding模型名称', 'ai', '启用外部向量模型时使用的模型名'),
  ('ai.rag.enabled', 'true', '是否启用AI伴学RAG增强', 'ai', '自动召回图谱邻接点、相似卡片与个人笔记'),
  ('ai.rag.top_k', '5', 'RAG上下文最大召回条数', 'ai', '单次伴学请求召回的相关卡片上限');

-- 3. 真题与模拟试卷主表
CREATE TABLE IF NOT EXISTS biz_exam_paper (
  paper_id BIGINT PRIMARY KEY AUTO_INCREMENT COMMENT '试卷ID',
  subject_id BIGINT NOT NULL DEFAULT 0 COMMENT '所属科目ID(0表示综合卷408/308)',
  title VARCHAR(160) NOT NULL COMMENT '试卷名称',
  exam_year INT DEFAULT NULL COMMENT '年份(模拟卷为NULL)',
  paper_type VARCHAR(24) NOT NULL DEFAULT 'REAL_EXAM' COMMENT 'REAL_EXAM/MOCK/CHAPTER_SET',
  duration_minutes INT NOT NULL DEFAULT 120 COMMENT '建议答题时长(分钟)',
  total_score DECIMAL(6,2) NOT NULL DEFAULT 100.00 COMMENT '满分',
  question_count INT NOT NULL DEFAULT 0 COMMENT '题目总数',
  status VARCHAR(16) NOT NULL DEFAULT 'DRAFT' COMMENT 'DRAFT/PUBLISHED/ARCHIVED',
  create_by BIGINT DEFAULT NULL COMMENT '创建人ID',
  create_time DATETIME DEFAULT CURRENT_TIMESTAMP,
  update_time DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  INDEX idx_subject_status (subject_id, status),
  INDEX idx_exam_year (exam_year)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='真题与模拟试卷主表';

-- 4. 真题与模拟试卷题目表
CREATE TABLE IF NOT EXISTS biz_exam_question (
  question_id BIGINT PRIMARY KEY AUTO_INCREMENT COMMENT '题目ID',
  paper_id BIGINT NOT NULL COMMENT '试卷ID',
  subject_id BIGINT NOT NULL COMMENT '科目ID',
  chapter_id BIGINT DEFAULT NULL COMMENT '关联章节ID',
  related_card_id BIGINT DEFAULT NULL COMMENT '关联知识点卡片ID',
  question_no INT NOT NULL COMMENT '题号',
  question_type VARCHAR(16) NOT NULL COMMENT 'SINGLE/MULTIPLE/ESSAY',
  stem TEXT NOT NULL COMMENT '题干(Markdown/LaTeX)',
  options_json TEXT DEFAULT NULL COMMENT '选项JSON数组(客观题)',
  answer TEXT NOT NULL COMMENT '标准答案',
  analysis TEXT DEFAULT NULL COMMENT '解析(Markdown/LaTeX)',
  score DECIMAL(5,2) NOT NULL DEFAULT 2.00 COMMENT '分值',
  difficulty_level INT NOT NULL DEFAULT 3 COMMENT '难度1-5',
  create_time DATETIME DEFAULT CURRENT_TIMESTAMP,
  update_time DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  INDEX idx_paper_no (paper_id, question_no),
  INDEX idx_subject_chapter (subject_id, chapter_id),
  INDEX idx_related_card (related_card_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='真题与模拟试卷题目表';

-- 5. 用户模考作答会话表
CREATE TABLE IF NOT EXISTS biz_exam_attempt (
  attempt_id BIGINT PRIMARY KEY AUTO_INCREMENT COMMENT '作答记录ID',
  paper_id BIGINT NOT NULL COMMENT '试卷ID',
  user_id BIGINT NOT NULL COMMENT '用户ID',
  status VARCHAR(16) NOT NULL DEFAULT 'IN_PROGRESS' COMMENT 'IN_PROGRESS/SUBMITTED',
  started_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  submitted_at DATETIME DEFAULT NULL,
  spent_seconds INT NOT NULL DEFAULT 0 COMMENT '总耗时(秒)',
  obtained_score DECIMAL(6,2) DEFAULT NULL COMMENT '得分',
  total_score DECIMAL(6,2) NOT NULL DEFAULT 100.00 COMMENT '总分快照',
  correct_count INT NOT NULL DEFAULT 0 COMMENT '答对题数',
  wrong_count INT NOT NULL DEFAULT 0 COMMENT '答错题数',
  diagnosis_json TEXT DEFAULT NULL COMMENT '分章节/分题型正确率诊断JSON',
  INDEX idx_user_paper (user_id, paper_id, started_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='用户模考作答会话表';

-- 6. 用户模考逐题答题明细表
CREATE TABLE IF NOT EXISTS biz_exam_answer (
  answer_id BIGINT PRIMARY KEY AUTO_INCREMENT COMMENT '答题明细ID',
  attempt_id BIGINT NOT NULL COMMENT '作答会话ID',
  question_id BIGINT NOT NULL COMMENT '题目ID',
  user_answer TEXT DEFAULT NULL COMMENT '用户作答内容',
  is_correct TINYINT DEFAULT NULL COMMENT '是否正确: 1对 0错 NULL待评',
  score_awarded DECIMAL(5,2) DEFAULT NULL COMMENT '该题得分',
  ai_feedback TEXT DEFAULT NULL COMMENT 'AI批改评语',
  converted_card_id BIGINT DEFAULT NULL COMMENT '错题转存后的卡片ID',
  spent_seconds INT NOT NULL DEFAULT 0,
  UNIQUE KEY uk_attempt_question (attempt_id, question_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='用户模考逐题答题明细表';

-- 7. 知识点关联图谱边表
CREATE TABLE IF NOT EXISTS biz_knowledge_edge (
  edge_id BIGINT PRIMARY KEY AUTO_INCREMENT COMMENT '关系边ID',
  subject_id BIGINT NOT NULL COMMENT '主科目ID',
  source_card_id BIGINT NOT NULL COMMENT '起点卡片ID',
  target_card_id BIGINT NOT NULL COMMENT '终点卡片ID',
  edge_type VARCHAR(24) NOT NULL COMMENT 'PREREQUISITE/CONFUSABLE/RELATED',
  weight DECIMAL(4,3) NOT NULL DEFAULT 0.800 COMMENT '关联强度0-1',
  reason VARCHAR(255) DEFAULT NULL COMMENT '关联说明',
  source_type VARCHAR(16) NOT NULL DEFAULT 'MANUAL' COMMENT 'MANUAL/AI_SUGGEST/EMBEDDING',
  audit_status VARCHAR(16) NOT NULL DEFAULT 'APPROVED' COMMENT 'APPROVED/PENDING/REJECTED',
  create_by BIGINT DEFAULT NULL,
  create_time DATETIME DEFAULT CURRENT_TIMESTAMP,
  UNIQUE KEY uk_src_tgt_type (source_card_id, target_card_id, edge_type),
  INDEX idx_subject_type (subject_id, edge_type),
  INDEX idx_target_card (target_card_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='知识点关联图谱边表';

-- 8. 卡片语义向量与词法索引表
CREATE TABLE IF NOT EXISTS biz_card_embedding (
  card_id BIGINT PRIMARY KEY COMMENT '卡片ID',
  subject_id BIGINT NOT NULL COMMENT '科目ID',
  content_hash VARCHAR(64) NOT NULL COMMENT '正反面内容SHA-256哈希',
  model_name VARCHAR(64) NOT NULL COMMENT '向量模型名或LEXICAL_TFIDF',
  dimensions INT NOT NULL DEFAULT 0 COMMENT '向量维度',
  vector_json MEDIUMTEXT DEFAULT NULL COMMENT 'float数组JSON',
  keywords_json TEXT DEFAULT NULL COMMENT '词法降级关键词权重JSON',
  status VARCHAR(16) NOT NULL DEFAULT 'PENDING' COMMENT 'PENDING/READY/FAILED',
  update_time DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  INDEX idx_subject_status (subject_id, status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='卡片语义向量与词法索引表';
