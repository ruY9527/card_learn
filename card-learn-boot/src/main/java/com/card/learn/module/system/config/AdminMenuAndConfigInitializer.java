package com.card.learn.module.system.config;

import com.card.learn.module.system.service.ILearnPlatformConfigService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * v6.8 管理后台缺失菜单与学习端统一配置幂等初始化器
 * <p>启动时自动：</p>
 * <ol>
 *   <li>将 sys_config.config_value 扩容为 TEXT（兼容存量库的 varchar(500)）；</li>
 *   <li>补齐 7 个已有“隐身”后台页 + 3 个新增治理页的 sys_menu 并授权给 admin / system_admin；</li>
 *   <li>确保 sys_config 存在默认 learn_platform_config 配置。</li>
 * </ol>
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class AdminMenuAndConfigInitializer implements ApplicationRunner {

    private final JdbcTemplate jdbcTemplate;
    private final ILearnPlatformConfigService learnPlatformConfigService;

    @Override
    public void run(ApplicationArguments args) {
        try {
            ensureConfigValueTextColumn();
            seedMissingAdminMenus();
            learnPlatformConfigService.getConfig();
        } catch (Exception e) {
            log.warn("AdminMenuAndConfigInitializer skipped: {}", e.getMessage());
        }
    }

    private void ensureConfigValueTextColumn() {
        try {
            List<String> types = jdbcTemplate.queryForList(
                    "SELECT DATA_TYPE FROM INFORMATION_SCHEMA.COLUMNS "
                            + "WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'sys_config' AND COLUMN_NAME = 'config_value'",
                    String.class);
            if (!types.isEmpty() && "varchar".equalsIgnoreCase(types.get(0))) {
                jdbcTemplate.execute("ALTER TABLE sys_config MODIFY COLUMN config_value TEXT NOT NULL COMMENT '配置值'");
                log.info("Auto-widened sys_config.config_value from VARCHAR to TEXT");
            }
        } catch (Exception e) {
            log.warn("Skip sys_config column check: {}", e.getMessage());
        }
    }

    private void seedMissingAdminMenus() {
        // 内容管理 (parent: 内容管理)
        ensureMenu("内容管理", "章节管理", 5, "chapter", "views/content/chapter/index.vue", "content:chapter", "Collection");
        ensureMenu("内容管理", "教材抽卡流水线", 6, "pipeline", "views/content/pipeline/index.vue", "content:pipeline", "Upload");
        ensureMenu("内容管理", "导入导出中心", 7, "transfer", "views/content/transfer/index.vue", "content:transfer", "FolderOpened");
        ensureMenu("内容管理", "题库健康度巡检", 8, "quality", "views/content/quality/index.vue", "content:quality", "Finished");
        ensureMenu("内容管理", "真题试卷管理", 9, "exam", "views/content/exam/index.vue", "content:exam", "Document");
        ensureMenu("内容管理", "知识图谱管理", 10, "graph", "views/content/graph/index.vue", "content:graph", "Share");

        // 用户反馈 / 社区治理 (parent: 用户反馈)
        ensureMenu("用户反馈", "共创审核与激励", 5, "contribution", "views/feedback/contribution/index.vue", "feedback:contribution", "CircleCheck");
        ensureMenu("用户反馈", "广场与自习室", 6, "community", "views/community/index.vue", "community:manage", "Connection");

        // 数据统计 (parent: 数据统计)
        ensureMenu("数据统计", "运营可观测总览", 5, "ops", "views/stats/ops/index.vue", "stats:ops", "Monitor");

        // 系统管理 (parent: 系统管理)
        ensureMenu("系统管理", "学习端配置中心", 8, "system/learn-config", "views/system/learn-config/index.vue", "system:learn-config", "Tools");
    }

    private void ensureMenu(String parentName, String menuName, int orderNum, String path,
                            String component, String perms, String icon) {
        List<Long> parentIds = jdbcTemplate.queryForList(
                "SELECT menu_id FROM sys_menu WHERE menu_name = ? AND menu_type = 'M' LIMIT 1",
                Long.class, parentName);
        if (parentIds.isEmpty()) {
            return;
        }
        Long parentId = parentIds.get(0);

        List<Long> existing = jdbcTemplate.queryForList(
                "SELECT menu_id FROM sys_menu WHERE component = ? LIMIT 1",
                Long.class, component);
        Long menuId;
        if (existing.isEmpty()) {
            jdbcTemplate.update(
                    "INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, perms, menu_type, icon, hidden) "
                            + "VALUES (?, ?, ?, ?, ?, ?, 'C', ?, '0')",
                    menuName, parentId, orderNum, path, component, perms, icon);
            List<Long> created = jdbcTemplate.queryForList(
                    "SELECT menu_id FROM sys_menu WHERE component = ? LIMIT 1",
                    Long.class, component);
            if (created.isEmpty()) {
                return;
            }
            menuId = created.get(0);
            log.info("Auto-seeded admin menu: {} -> {}", menuName, path);
        } else {
            menuId = existing.get(0);
        }

        // 幂等授权给 admin / system_admin 角色
        List<Long> roleIds = jdbcTemplate.queryForList(
                "SELECT role_id FROM sys_role WHERE role_key IN ('admin', 'system_admin')",
                Long.class);
        for (Long roleId : roleIds) {
            Integer cnt = jdbcTemplate.queryForObject(
                    "SELECT COUNT(1) FROM sys_role_menu WHERE role_id = ? AND menu_id = ?",
                    Integer.class, roleId, menuId);
            if (cnt == null || cnt == 0) {
                jdbcTemplate.update(
                        "INSERT INTO sys_role_menu (role_id, menu_id) VALUES (?, ?)",
                        roleId, menuId);
            }
        }
    }
}
