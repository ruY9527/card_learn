-- ============================================================================
-- Card Learn v7.0 Migration: 多模型 AI 网关、三级上下文记忆与多 AI 协同对话
-- 日期: 2026-12-30
-- 说明: 可安全重复执行（表级 IF NOT EXISTS，列级通过存储过程幂等检查）
-- ============================================================================

-- 1. 多模型 AI 供应商档案表
CREATE TABLE IF NOT EXISTS biz_ai_model_profile (
    profile_id BIGINT PRIMARY KEY AUTO_INCREMENT COMMENT '模型档案ID',
    profile_name VARCHAR(64) NOT NULL COMMENT '展示名称',
    provider_code VARCHAR(32) NOT NULL DEFAULT 'OPENAI' COMMENT '厂商编码',
    protocol VARCHAR(24) NOT NULL DEFAULT 'OPENAI_COMPATIBLE' COMMENT '协议类型',
    base_url VARCHAR(255) NOT NULL COMMENT '接口地址',
    api_key VARCHAR(512) NOT NULL DEFAULT '' COMMENT '服务端API Key',
    model_name VARCHAR(100) NOT NULL COMMENT '模型名',
    temperature DECIMAL(3,2) NOT NULL DEFAULT 0.70 COMMENT '默认采样温度',
    max_tokens INT NOT NULL DEFAULT 2048 COMMENT '最大输出Token',
    timeout_seconds INT NOT NULL DEFAULT 60 COMMENT '请求超时秒数',
    context_window INT NOT NULL DEFAULT 32768 COMMENT '上下文窗口上限',
    supports_stream TINYINT NOT NULL DEFAULT 1 COMMENT '是否支持SSE流式',
    allow_learner_select TINYINT NOT NULL DEFAULT 1 COMMENT '是否允许学习端选用',
    is_default TINYINT NOT NULL DEFAULT 0 COMMENT '是否全局默认模型',
    priority INT NOT NULL DEFAULT 10 COMMENT '降级优先级(越小越优先)',
    enabled TINYINT NOT NULL DEFAULT 1 COMMENT '是否启用',
    input_price_per_1m DECIMAL(10,4) DEFAULT NULL COMMENT '每百万输入Token价格',
    output_price_per_1m DECIMAL(10,4) DEFAULT NULL COMMENT '每百万输出Token价格',
    remark VARCHAR(255) DEFAULT NULL COMMENT '备注',
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP,
    update_time DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    INDEX idx_enabled_priority (enabled, priority)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='多模型AI供应商档案表';

-- 2. 多 AI 自主协同对话会话表
CREATE TABLE IF NOT EXISTS biz_ai_discussion_session (
    discussion_id BIGINT PRIMARY KEY AUTO_INCREMENT COMMENT '协同对话ID',
    user_id BIGINT NOT NULL COMMENT '所属用户ID',
    session_type VARCHAR(20) NOT NULL DEFAULT 'ROUNDTABLE' COMMENT 'ROUNDTABLE/ARENA',
    script_code VARCHAR(40) NOT NULL DEFAULT 'EXAM_TRIO' COMMENT '协作剧本编码',
    title VARCHAR(160) NOT NULL COMMENT '会话标题',
    topic TEXT NOT NULL COMMENT '讨论议题或题目内容',
    card_id BIGINT DEFAULT NULL COMMENT '可选绑定卡片ID',
    subject_id BIGINT DEFAULT NULL COMMENT '可选绑定科目ID',
    participants_json TEXT NOT NULL COMMENT '参与AI席位JSON',
    max_rounds INT NOT NULL DEFAULT 3 COMMENT '最大讨论轮数',
    current_round INT NOT NULL DEFAULT 0 COMMENT '当前已完成轮数',
    next_speaker_index INT NOT NULL DEFAULT 0 COMMENT '下一发言AI下标',
    status VARCHAR(20) NOT NULL DEFAULT 'IDLE' COMMENT 'IDLE/RUNNING/PAUSED/COMPLETED',
    summary_text TEXT DEFAULT NULL COMMENT '最终精讲总结Markdown',
    total_tokens INT NOT NULL DEFAULT 0 COMMENT '累计消耗Token',
    last_active_at DATETIME DEFAULT CURRENT_TIMESTAMP,
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_user_active (user_id, last_active_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='多AI自主协同对话会话表';

-- 3. 多 AI 自主协同对话消息明细表
CREATE TABLE IF NOT EXISTS biz_ai_discussion_message (
    message_id BIGINT PRIMARY KEY AUTO_INCREMENT COMMENT '消息ID',
    discussion_id BIGINT NOT NULL COMMENT '协同会话ID',
    round_no INT NOT NULL DEFAULT 1 COMMENT '所属轮次',
    speaker_type VARCHAR(20) NOT NULL DEFAULT 'AGENT' COMMENT 'USER/AGENT/SUMMARY',
    speaker_name VARCHAR(64) NOT NULL COMMENT '发言者名称',
    speaker_role VARCHAR(40) DEFAULT NULL COMMENT '角色标识',
    profile_id BIGINT DEFAULT NULL COMMENT '使用的模型档案ID',
    model_name VARCHAR(100) DEFAULT NULL COMMENT '实际响应模型名',
    content TEXT NOT NULL COMMENT '发言Markdown内容',
    token_used INT NOT NULL DEFAULT 0 COMMENT '本条消耗Token',
    latency_ms INT NOT NULL DEFAULT 0 COMMENT '耗时毫秒',
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_disc_msg (discussion_id, message_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='多AI自主协同对话消息明细表';

-- 4. 幂等扩展 biz_ai_tutor_session 与 biz_ai_usage_log 字段
DROP PROCEDURE IF EXISTS migrate_v7_ai_columns;
DELIMITER //
CREATE PROCEDURE migrate_v7_ai_columns()
BEGIN
    IF NOT EXISTS (
        SELECT 1 FROM INFORMATION_SCHEMA.COLUMNS
        WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'biz_ai_tutor_session' AND COLUMN_NAME = 'profile_id'
    ) THEN
        ALTER TABLE biz_ai_tutor_session ADD COLUMN profile_id BIGINT DEFAULT NULL COMMENT '会话当前绑定模型档案ID';
    END IF;

    IF NOT EXISTS (
        SELECT 1 FROM INFORMATION_SCHEMA.COLUMNS
        WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'biz_ai_tutor_session' AND COLUMN_NAME = 'summary_text'
    ) THEN
        ALTER TABLE biz_ai_tutor_session ADD COLUMN summary_text TEXT DEFAULT NULL COMMENT 'L2滚动压缩摘要';
    END IF;

    IF NOT EXISTS (
        SELECT 1 FROM INFORMATION_SCHEMA.COLUMNS
        WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'biz_ai_tutor_session' AND COLUMN_NAME = 'summary_until_msg_id'
    ) THEN
        ALTER TABLE biz_ai_tutor_session ADD COLUMN summary_until_msg_id BIGINT DEFAULT NULL COMMENT '已摘要到的消息ID水位线';
    END IF;

    IF NOT EXISTS (
        SELECT 1 FROM INFORMATION_SCHEMA.COLUMNS
        WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'biz_ai_tutor_session' AND COLUMN_NAME = 'context_config_json'
    ) THEN
        ALTER TABLE biz_ai_tutor_session ADD COLUMN context_config_json VARCHAR(500) DEFAULT NULL COMMENT '会话级上下文偏好JSON';
    END IF;

    IF NOT EXISTS (
        SELECT 1 FROM INFORMATION_SCHEMA.COLUMNS
        WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'biz_ai_usage_log' AND COLUMN_NAME = 'profile_id'
    ) THEN
        ALTER TABLE biz_ai_usage_log ADD COLUMN profile_id BIGINT DEFAULT NULL COMMENT '命中的模型档案ID';
    END IF;

    IF NOT EXISTS (
        SELECT 1 FROM INFORMATION_SCHEMA.COLUMNS
        WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'biz_ai_usage_log' AND COLUMN_NAME = 'fallback_used'
    ) THEN
        ALTER TABLE biz_ai_usage_log ADD COLUMN fallback_used TINYINT NOT NULL DEFAULT 0 COMMENT '是否触发主备故障转移(0否1是)';
    END IF;
END //
DELIMITER ;
CALL migrate_v7_ai_columns();
DROP PROCEDURE IF EXISTS migrate_v7_ai_columns;
