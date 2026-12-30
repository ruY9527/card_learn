package com.card.learn.module.ai.config;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * v7.0 多模型网关与多 AI 协同对话幂等建表/加列初始化器
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class AiV7SchemaInitializer implements ApplicationRunner {

    private final JdbcTemplate jdbcTemplate;

    @Override
    public void run(ApplicationArguments args) {
        try {
            createModelProfileTable();
            createDiscussionTables();
            alterTutorSessionColumns();
            alterUsageLogColumns();
            migrateLegacyAiConfigIfNeeded();
        } catch (Exception e) {
            log.warn("AiV7SchemaInitializer skipped: {}", e.getMessage());
        }
    }

    private void createModelProfileTable() {
        jdbcTemplate.execute(
                "CREATE TABLE IF NOT EXISTS biz_ai_model_profile ("
                        + "profile_id BIGINT PRIMARY KEY AUTO_INCREMENT COMMENT '模型档案ID',"
                        + "profile_name VARCHAR(64) NOT NULL COMMENT '展示名称',"
                        + "provider_code VARCHAR(32) NOT NULL DEFAULT 'OPENAI' COMMENT '厂商编码',"
                        + "protocol VARCHAR(24) NOT NULL DEFAULT 'OPENAI_COMPATIBLE' COMMENT '协议类型',"
                        + "base_url VARCHAR(255) NOT NULL COMMENT '接口地址',"
                        + "api_key VARCHAR(512) NOT NULL DEFAULT '' COMMENT '服务端API Key',"
                        + "model_name VARCHAR(100) NOT NULL COMMENT '模型名',"
                        + "temperature DECIMAL(3,2) NOT NULL DEFAULT 0.70 COMMENT '默认采样温度',"
                        + "max_tokens INT NOT NULL DEFAULT 2048 COMMENT '最大输出Token',"
                        + "timeout_seconds INT NOT NULL DEFAULT 60 COMMENT '请求超时秒数',"
                        + "context_window INT NOT NULL DEFAULT 32768 COMMENT '上下文窗口上限',"
                        + "supports_stream TINYINT NOT NULL DEFAULT 1 COMMENT '是否支持SSE流式',"
                        + "allow_learner_select TINYINT NOT NULL DEFAULT 1 COMMENT '是否允许学习端选用',"
                        + "is_default TINYINT NOT NULL DEFAULT 0 COMMENT '是否全局默认模型',"
                        + "priority INT NOT NULL DEFAULT 10 COMMENT '降级优先级(越小越优先)',"
                        + "enabled TINYINT NOT NULL DEFAULT 1 COMMENT '是否启用',"
                        + "input_price_per_1m DECIMAL(10,4) DEFAULT NULL COMMENT '每百万输入Token价格',"
                        + "output_price_per_1m DECIMAL(10,4) DEFAULT NULL COMMENT '每百万输出Token价格',"
                        + "remark VARCHAR(255) DEFAULT NULL COMMENT '备注',"
                        + "create_time DATETIME DEFAULT CURRENT_TIMESTAMP,"
                        + "update_time DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,"
                        + "INDEX idx_enabled_priority (enabled, priority)"
                        + ") ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='多模型AI供应商档案表'");
    }

    private void createDiscussionTables() {
        jdbcTemplate.execute(
                "CREATE TABLE IF NOT EXISTS biz_ai_discussion_session ("
                        + "discussion_id BIGINT PRIMARY KEY AUTO_INCREMENT COMMENT '协同对话ID',"
                        + "user_id BIGINT NOT NULL COMMENT '所属用户ID',"
                        + "session_type VARCHAR(20) NOT NULL DEFAULT 'ROUNDTABLE' COMMENT 'ROUNDTABLE/ARENA',"
                        + "script_code VARCHAR(40) NOT NULL DEFAULT 'EXAM_TRIO' COMMENT '协作剧本编码',"
                        + "title VARCHAR(160) NOT NULL COMMENT '会话标题',"
                        + "topic TEXT NOT NULL COMMENT '讨论议题或题目内容',"
                        + "card_id BIGINT DEFAULT NULL COMMENT '可选绑定卡片ID',"
                        + "subject_id BIGINT DEFAULT NULL COMMENT '可选绑定科目ID',"
                        + "participants_json TEXT NOT NULL COMMENT '参与AI席位JSON',"
                        + "max_rounds INT NOT NULL DEFAULT 3 COMMENT '最大讨论轮数',"
                        + "current_round INT NOT NULL DEFAULT 0 COMMENT '当前已完成轮数',"
                        + "next_speaker_index INT NOT NULL DEFAULT 0 COMMENT '下一发言AI下标',"
                        + "status VARCHAR(20) NOT NULL DEFAULT 'IDLE' COMMENT 'IDLE/RUNNING/PAUSED/COMPLETED',"
                        + "summary_text TEXT DEFAULT NULL COMMENT '最终精讲总结Markdown',"
                        + "total_tokens INT NOT NULL DEFAULT 0 COMMENT '累计消耗Token',"
                        + "last_active_at DATETIME DEFAULT CURRENT_TIMESTAMP,"
                        + "create_time DATETIME DEFAULT CURRENT_TIMESTAMP,"
                        + "INDEX idx_user_active (user_id, last_active_at)"
                        + ") ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='多AI自主协同对话会话表'");

        jdbcTemplate.execute(
                "CREATE TABLE IF NOT EXISTS biz_ai_discussion_message ("
                        + "message_id BIGINT PRIMARY KEY AUTO_INCREMENT COMMENT '消息ID',"
                        + "discussion_id BIGINT NOT NULL COMMENT '协同会话ID',"
                        + "round_no INT NOT NULL DEFAULT 1 COMMENT '所属轮次',"
                        + "speaker_type VARCHAR(20) NOT NULL DEFAULT 'AGENT' COMMENT 'USER/AGENT/SUMMARY',"
                        + "speaker_name VARCHAR(64) NOT NULL COMMENT '发言者名称',"
                        + "speaker_role VARCHAR(40) DEFAULT NULL COMMENT '角色标识',"
                        + "profile_id BIGINT DEFAULT NULL COMMENT '使用的模型档案ID',"
                        + "model_name VARCHAR(100) DEFAULT NULL COMMENT '实际响应模型名',"
                        + "content TEXT NOT NULL COMMENT '发言Markdown内容',"
                        + "token_used INT NOT NULL DEFAULT 0 COMMENT '本条消耗Token',"
                        + "latency_ms INT NOT NULL DEFAULT 0 COMMENT '耗时毫秒',"
                        + "create_time DATETIME DEFAULT CURRENT_TIMESTAMP,"
                        + "INDEX idx_disc_msg (discussion_id, message_id)"
                        + ") ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='多AI自主协同对话消息明细表'");
    }

    private void alterTutorSessionColumns() {
        ensureColumn("biz_ai_tutor_session", "profile_id", "BIGINT DEFAULT NULL COMMENT '会话当前绑定模型档案ID'");
        ensureColumn("biz_ai_tutor_session", "summary_text", "TEXT DEFAULT NULL COMMENT 'L2滚动压缩摘要'");
        ensureColumn("biz_ai_tutor_session", "summary_until_msg_id", "BIGINT DEFAULT NULL COMMENT '已摘要到的消息ID水位线'");
        ensureColumn("biz_ai_tutor_session", "context_config_json", "VARCHAR(500) DEFAULT NULL COMMENT '会话级上下文偏好JSON'");
    }

    private void alterUsageLogColumns() {
        ensureColumn("biz_ai_usage_log", "profile_id", "BIGINT DEFAULT NULL COMMENT '命中的模型档案ID'");
        ensureColumn("biz_ai_usage_log", "fallback_used", "TINYINT NOT NULL DEFAULT 0 COMMENT '是否触发主备故障转移(0否1是)'");
    }

    private void ensureColumn(String tableName, String columnName, String columnDef) {
        try {
            List<String> cols = jdbcTemplate.queryForList(
                    "SELECT COLUMN_NAME FROM INFORMATION_SCHEMA.COLUMNS "
                            + "WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = ? AND COLUMN_NAME = ?",
                    String.class, tableName, columnName);
            if (cols.isEmpty()) {
                jdbcTemplate.execute("ALTER TABLE " + tableName + " ADD COLUMN " + columnName + " " + columnDef);
                log.info("Auto-added column {}.{}", tableName, columnName);
            }
        } catch (Exception e) {
            log.warn("Skip add column {}.{}: {}", tableName, columnName, e.getMessage());
        }
    }

    private void migrateLegacyAiConfigIfNeeded() {
        try {
            Integer cnt = jdbcTemplate.queryForObject("SELECT COUNT(1) FROM biz_ai_model_profile", Integer.class);
            if (cnt != null && cnt > 0) {
                return;
            }
            String baseUrl = querySysConfig("ai.base_url");
            String apiKey = querySysConfig("ai.api_key");
            String model = querySysConfig("ai.model");
            if (baseUrl == null || baseUrl.trim().isEmpty()) {
                return;
            }
            String modelName = (model == null || model.trim().isEmpty()) ? "gpt-4o-mini" : model.trim();
            jdbcTemplate.update(
                    "INSERT INTO biz_ai_model_profile "
                            + "(profile_name, provider_code, protocol, base_url, api_key, model_name, "
                            + "temperature, max_tokens, timeout_seconds, context_window, supports_stream, "
                            + "allow_learner_select, is_default, priority, enabled, remark) "
                            + "VALUES (?, ?, 'OPENAI_COMPATIBLE', ?, ?, ?, 0.70, 2048, 60, 32768, 1, 1, 1, 1, 1, ?)",
                    "默认主力模型 (" + modelName + ")",
                    detectProvider(baseUrl),
                    baseUrl.trim(),
                    apiKey == null ? "" : apiKey.trim(),
                    modelName,
                    "由旧版单模型 ai.* 配置自动迁移");
            log.info("Auto-migrated legacy ai.* config into biz_ai_model_profile: {}", modelName);
        } catch (Exception e) {
            log.warn("Skip legacy ai config migration: {}", e.getMessage());
        }
    }

    private String querySysConfig(String key) {
        List<String> list = jdbcTemplate.queryForList(
                "SELECT config_value FROM sys_config WHERE config_key = ? LIMIT 1", String.class, key);
        return list.isEmpty() ? null : list.get(0);
    }

    private String detectProvider(String baseUrl) {
        String lower = baseUrl.toLowerCase();
        if (lower.contains("deepseek")) return "DEEPSEEK";
        if (lower.contains("dashscope") || lower.contains("aliyuncs")) return "QWEN";
        if (lower.contains("moonshot")) return "KIMI";
        if (lower.contains("bigmodel")) return "ZHIPU";
        if (lower.contains("generativelanguage")) return "GEMINI";
        if (lower.contains("localhost") || lower.contains("127.0.0.1")) return "OLLAMA";
        return "OPENAI";
    }
}
