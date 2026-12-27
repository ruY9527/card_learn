-- =====================================================================
-- v3.0 多轮 AI 苏格拉底私教与实时自习室（幂等迁移，仅新增 2 张表）
-- 适用 MySQL 8.0，全部 CREATE TABLE IF NOT EXISTS，可重复执行
-- =====================================================================

CREATE TABLE IF NOT EXISTS biz_ai_tutor_session (
  session_id BIGINT PRIMARY KEY AUTO_INCREMENT COMMENT '私教会话ID',
  user_id BIGINT NOT NULL COMMENT '用户ID',
  card_id BIGINT DEFAULT NULL COMMENT '绑定的知识点卡片ID(可选)',
  subject_id BIGINT DEFAULT NULL COMMENT '所属科目ID',
  title VARCHAR(128) NOT NULL COMMENT '会话标题',
  mode VARCHAR(24) NOT NULL DEFAULT 'SOCRATIC' COMMENT 'SOCRATIC/QA/EXAMPLE',
  message_count INT NOT NULL DEFAULT 0 COMMENT '累计消息数',
  last_active_at DATETIME DEFAULT CURRENT_TIMESTAMP,
  create_time DATETIME DEFAULT CURRENT_TIMESTAMP,
  INDEX idx_user_active (user_id, last_active_at),
  INDEX idx_user_card (user_id, card_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='AI多轮苏格拉底私教会话表';

CREATE TABLE IF NOT EXISTS biz_ai_tutor_message (
  message_id BIGINT PRIMARY KEY AUTO_INCREMENT COMMENT '消息ID',
  session_id BIGINT NOT NULL COMMENT '会话ID',
  role VARCHAR(16) NOT NULL COMMENT 'user/assistant',
  content TEXT NOT NULL COMMENT '消息Markdown内容',
  rag_sources_json TEXT DEFAULT NULL COMMENT '引用的RAG卡片来源JSON',
  model_name VARCHAR(64) DEFAULT NULL COMMENT '生成模型名',
  token_used INT NOT NULL DEFAULT 0 COMMENT '消耗Token估算',
  create_time DATETIME DEFAULT CURRENT_TIMESTAMP,
  INDEX idx_session_time (session_id, create_time)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='AI多轮私教消息明细表';
