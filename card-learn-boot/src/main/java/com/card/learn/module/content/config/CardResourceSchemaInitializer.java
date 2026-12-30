package com.card.learn.module.content.config;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/**
 * 卡片扩展资料表幂等自动建表兜底（v6.7）
 * <p>确保未手动执行 V6.7 增量 SQL 的存量库在启动时也能自动创建 biz_card_resource 表，避免 500 报错。</p>
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class CardResourceSchemaInitializer implements ApplicationRunner {

    private static final String CREATE_TABLE_SQL =
            "CREATE TABLE IF NOT EXISTS biz_card_resource ("
            + "resource_id BIGINT PRIMARY KEY AUTO_INCREMENT COMMENT '扩展资料ID',"
            + "card_id BIGINT NOT NULL COMMENT '关联知识点卡片ID',"
            + "resource_type VARCHAR(20) NOT NULL DEFAULT 'ARTICLE' COMMENT '资料类型：ARTICLE/VIDEO/DOC',"
            + "title VARCHAR(200) NOT NULL COMMENT '资料标题',"
            + "url VARCHAR(1024) NOT NULL COMMENT '外链地址（仅允许 http/https）',"
            + "platform VARCHAR(40) NOT NULL DEFAULT 'WEB' COMMENT '来源平台',"
            + "start_seconds INT DEFAULT NULL COMMENT '视频空降时间戳（秒）',"
            + "extracted_summary TEXT DEFAULT NULL COMMENT '抓取或AI提炼的知识要点摘要',"
            + "scope VARCHAR(20) NOT NULL DEFAULT 'PUBLIC' COMMENT '可见范围：PUBLIC/PRIVATE',"
            + "create_by BIGINT DEFAULT NULL COMMENT '创建人ID',"
            + "sort_order INT NOT NULL DEFAULT 0 COMMENT '排序号（升序）',"
            + "link_status VARCHAR(20) NOT NULL DEFAULT 'UNKNOWN' COMMENT '外链巡检状态：OK/BROKEN/UNKNOWN',"
            + "last_checked_at DATETIME DEFAULT NULL COMMENT '最近一次连通性检测时间',"
            + "del_flag CHAR(1) NOT NULL DEFAULT '0' COMMENT '删除标志（0正常 2删除）',"
            + "create_time DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',"
            + "update_time DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',"
            + "INDEX idx_card_scope (card_id, scope, del_flag),"
            + "INDEX idx_card_sort (card_id, sort_order, resource_id),"
            + "INDEX idx_link_status (link_status, del_flag)"
            + ") ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='卡片扩展资料表（文章/视频URL与摘要）'";

    private final JdbcTemplate jdbcTemplate;

    @Override
    public void run(ApplicationArguments args) {
        try {
            jdbcTemplate.execute(CREATE_TABLE_SQL);
        } catch (Exception e) {
            log.warn("Auto-init biz_card_resource skipped: {}", e.getMessage());
        }
    }
}
