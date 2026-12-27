-- ============================================================================
-- v1.7 幂等数据库迁移脚本：多学科内容生产与导入导出闭环
-- 创建日期：2026-12-16
-- 包含：
--   1. sys_config 新增 pipeline.* 默认配置项（INSERT IGNORE）
--   2. biz_pipeline_job（教材抽卡异步任务表）
--   3. biz_pipeline_stage_log（流水线分阶段执行日志表）
--   4. biz_transfer_log（批量导入导出审计记录表）
-- ============================================================================

-- 1. sys_config 幂等写入默认配置
INSERT IGNORE INTO sys_config (config_key, config_value, config_desc)
VALUES
  ('pipeline.enabled', 'false', '后台教材异步抽卡总开关(true/false)'),
  ('pipeline.python_bin', 'python', 'Python可执行文件路径(python/python3或虚拟环境路径)'),
  ('pipeline.script_dir', 'scripts', 'pipeline_cli.py所在目录路径'),
  ('pipeline.work_dir', 'scripts/work_dir', '教材抽卡流水线工作目录'),
  ('pipeline.upload_dir', 'uploads/books', '上传原始教材存储目录'),
  ('pipeline.max_file_size_mb', '50', '单文件上传大小上限(MB)'),
  ('pipeline.max_concurrent_jobs', '2', '单机最大并发抽卡任务数');

-- 2. 教材抽卡异步任务表
CREATE TABLE IF NOT EXISTS biz_pipeline_job (
  job_id BIGINT PRIMARY KEY AUTO_INCREMENT COMMENT '任务ID',
  book_slug VARCHAR(64) NOT NULL COMMENT '书籍唯一标识(安全目录名)',
  source_file_name VARCHAR(255) NOT NULL COMMENT '原始上传文件名',
  source_file_path VARCHAR(512) NOT NULL COMMENT '服务端存储路径',
  file_size_bytes BIGINT NOT NULL DEFAULT 0 COMMENT '文件大小(字节)',
  subject_id BIGINT NOT NULL COMMENT '目标科目ID',
  parser_mode VARCHAR(16) NOT NULL DEFAULT 'auto' COMMENT '解析模式: auto/text/epub/vlm/mineru',
  enable_judge TINYINT(1) NOT NULL DEFAULT 0 COMMENT '是否启用LLM质检打分',
  status VARCHAR(16) NOT NULL DEFAULT 'PENDING' COMMENT 'PENDING/RUNNING/COMPLETED/FAILED/CANCELLED',
  current_stage VARCHAR(16) DEFAULT NULL COMMENT 'PARSE/CHUNK/EXTRACT/VALIDATE/COMMIT',
  progress_percent INT NOT NULL DEFAULT 0 COMMENT '总体进度(0-100)',
  total_chunks INT NOT NULL DEFAULT 0 COMMENT '切块总数',
  passed_count INT NOT NULL DEFAULT 0 COMMENT '高分通过卡数',
  review_count INT NOT NULL DEFAULT 0 COMMENT '存疑待审卡数',
  rejected_count INT NOT NULL DEFAULT 0 COMMENT '拦截驳回卡数',
  committed_count INT NOT NULL DEFAULT 0 COMMENT '已提交入库/审批卡数',
  qa_report_md MEDIUMTEXT DEFAULT NULL COMMENT 'Stage4质检报告Markdown',
  error_msg VARCHAR(512) DEFAULT NULL COMMENT '失败原因摘要',
  create_by BIGINT NOT NULL COMMENT '发起管理员ID',
  start_time DATETIME DEFAULT NULL,
  finish_time DATETIME DEFAULT NULL,
  create_time DATETIME DEFAULT CURRENT_TIMESTAMP,
  update_time DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  UNIQUE KEY uk_book_slug (book_slug),
  INDEX idx_subject_status (subject_id, status),
  INDEX idx_create_time (create_time)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='教材抽卡异步任务表';

-- 3. 流水线分阶段执行日志表
CREATE TABLE IF NOT EXISTS biz_pipeline_stage_log (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  job_id BIGINT NOT NULL COMMENT '任务ID',
  stage VARCHAR(16) NOT NULL COMMENT 'PARSE/CHUNK/EXTRACT/VALIDATE/COMMIT',
  status VARCHAR(16) NOT NULL COMMENT 'RUNNING/SUCCESS/FAILED/SKIPPED',
  metrics_json VARCHAR(1024) DEFAULT NULL COMMENT '阶段产出统计JSON',
  log_tail TEXT DEFAULT NULL COMMENT '脱敏后的尾部输出日志(最多4KB)',
  duration_ms BIGINT NOT NULL DEFAULT 0 COMMENT '阶段耗时(毫秒)',
  start_time DATETIME DEFAULT CURRENT_TIMESTAMP,
  finish_time DATETIME DEFAULT NULL,
  INDEX idx_job_stage (job_id, stage)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='流水线分阶段执行日志表';

-- 4. 批量导入导出审计记录表
CREATE TABLE IF NOT EXISTS biz_transfer_log (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  user_id BIGINT NOT NULL COMMENT '操作用户ID',
  direction VARCHAR(16) NOT NULL COMMENT 'IMPORT / EXPORT',
  format VARCHAR(16) NOT NULL COMMENT 'JSON / MARKDOWN / ANKI_TSV / ZIP',
  scope_type VARCHAR(16) NOT NULL COMMENT 'SUBJECT / CHAPTER / DECK / BATCH',
  scope_id BIGINT DEFAULT NULL COMMENT '关联科目/章节/卡组ID',
  file_name VARCHAR(255) DEFAULT NULL COMMENT '文件名',
  total_count INT NOT NULL DEFAULT 0 COMMENT '处理总数',
  inserted_count INT NOT NULL DEFAULT 0 COMMENT '新增数',
  updated_count INT NOT NULL DEFAULT 0 COMMENT '更新数',
  skipped_count INT NOT NULL DEFAULT 0 COMMENT '跳过/重复数',
  failed_count INT NOT NULL DEFAULT 0 COMMENT '失败数',
  summary_json VARCHAR(1024) DEFAULT NULL COMMENT '明细摘要JSON',
  create_time DATETIME DEFAULT CURRENT_TIMESTAMP,
  INDEX idx_user_dir_time (user_id, direction, create_time)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='批量导入导出审计记录表';
