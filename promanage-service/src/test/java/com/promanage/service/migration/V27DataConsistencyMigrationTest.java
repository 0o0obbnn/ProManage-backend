package com.promanage.service.migration;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.Statement;

import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * V2.0.27 数据一致性迁移测试（PR-2）。
 * <p>
 * 在 H2(PostgreSQL 模式) 上执行 V2.0.27 迁移，断言：
 * <ol>
 *   <li>BaseEntity 审计列已补到 3 张 change-request 表 + tb_task_dependency（update_time）</li>
 *   <li>tags / document_tags 表已创建且结构正确</li>
 *   <li>13 张子表均有 organization_id 列</li>
 * </ol>
 * 遵循 known-issues #21：独立执行新脚本。因 V2.0.27 的回填依赖父表，
 * 本测试先建最小父表 schema（仅含 id + organization_id + FK 列），再跑 V2.0.27。
 * </p>
 */
class V27DataConsistencyMigrationTest {

    private static final String JDBC_URL = "jdbc:h2:mem:v27_data_consistency_test;MODE=PostgreSQL;DB_CLOSE_DELAY=-1";
    private static Connection connection;

    @BeforeAll
    static void runMigrations() throws Exception {
        connection = DriverManager.getConnection(JDBC_URL, "sa", "");
        try (Statement stmt = connection.createStatement()) {
            // 1. 建最小父表 schema（仅 V2.0.27 回填所需列），不跑 1153 行 baseline
            stmt.execute("CREATE TABLE tb_project (id BIGINT PRIMARY KEY, organization_id BIGINT, deleted BOOLEAN DEFAULT FALSE)");
            stmt.execute("CREATE TABLE tb_user (id BIGINT PRIMARY KEY, organization_id BIGINT)");
            stmt.execute("CREATE TABLE tb_document (id BIGINT PRIMARY KEY, organization_id BIGINT, deleted BOOLEAN DEFAULT FALSE)");
            stmt.execute("CREATE TABLE tb_task (id BIGINT PRIMARY KEY, organization_id BIGINT)");

            // 2. change-request 三表（baseline 结构的最小子集，含 V2.0.27 要 ALTER 的表）
            stmt.execute("CREATE TABLE tb_change_request (id BIGINT PRIMARY KEY, project_id BIGINT, deleted BOOLEAN DEFAULT FALSE, create_time TIMESTAMP DEFAULT CURRENT_TIMESTAMP)");
            stmt.execute("CREATE TABLE tb_change_request_approval (id BIGINT PRIMARY KEY, change_request_id BIGINT, deleted BOOLEAN DEFAULT FALSE, create_time TIMESTAMP DEFAULT CURRENT_TIMESTAMP)");
            stmt.execute("CREATE TABLE tb_change_request_impact (id BIGINT PRIMARY KEY, change_request_id BIGINT, deleted BOOLEAN DEFAULT FALSE, create_time TIMESTAMP DEFAULT CURRENT_TIMESTAMP)");

            // 3. 其余子表（最小子集：id + FK + deleted）
            stmt.execute("CREATE TABLE tb_document_attachment (id BIGINT PRIMARY KEY, document_id BIGINT)");
            stmt.execute("CREATE TABLE tb_document_version (id BIGINT PRIMARY KEY, document_id BIGINT)");
            stmt.execute("CREATE TABLE tb_project_activity (id BIGINT PRIMARY KEY, project_id BIGINT)");
            stmt.execute("CREATE TABLE tb_project_member (id BIGINT PRIMARY KEY, project_id BIGINT, deleted BOOLEAN DEFAULT FALSE)");
            stmt.execute("CREATE TABLE tb_task_activity (id BIGINT PRIMARY KEY, task_id BIGINT)");
            stmt.execute("CREATE TABLE tb_task_attachment (id BIGINT PRIMARY KEY, task_id BIGINT)");
            stmt.execute("CREATE TABLE tb_task_check_item (id BIGINT PRIMARY KEY, task_id BIGINT)");
            stmt.execute("CREATE TABLE tb_task_comment (id BIGINT PRIMARY KEY, task_id BIGINT)");
            stmt.execute("CREATE TABLE tb_task_dependency (id BIGINT PRIMARY KEY, task_id BIGINT, depends_on_task_id BIGINT, dependency_type VARCHAR(32), deleted BOOLEAN DEFAULT FALSE, create_time TIMESTAMP DEFAULT CURRENT_TIMESTAMP)");
            stmt.execute("CREATE TABLE tb_task_time_tracking (id BIGINT PRIMARY KEY, task_id BIGINT)");
            stmt.execute("CREATE TABLE tb_user_role (id BIGINT PRIMARY KEY, user_id BIGINT, role_id BIGINT)");

            // 4. 执行 V2.0.27 迁移（按 ; 分割逐条执行，跳过空行/注释行）
            String migration = readResource("db/migration/V2.0.27__fix_data_consistency_and_tenant_isolation.sql");
            executeSqlScript(stmt, migration);
        }
    }

    @AfterAll
    static void close() throws Exception {
        if (connection != null) {
            connection.close();
        }
    }

    @Test
    @DisplayName("tags 与 document_tags 表已创建")
    void tagTablesCreated() {
        assertTrue(tableExists("tags"), "tags 表未创建");
        assertTrue(tableExists("document_tags"), "document_tags 表未创建");
    }

    @Test
    @DisplayName("tags 表含核心业务列 + 审计列 + organization_id")
    void tagsColumnsComplete() {
        assertTrue(columnExists("tags", "name"));
        assertTrue(columnExists("tags", "color"));
        assertTrue(columnExists("tags", "project_id"));
        assertTrue(columnExists("tags", "usage_count"));
        assertTrue(columnExists("tags", "is_active"));
        assertTrue(columnExists("tags", "organization_id"));
        assertTrue(columnExists("tags", "deleted"));
        assertTrue(columnExists("tags", "creator_id"));
        assertTrue(columnExists("tags", "version"));
        assertTrue(columnExists("tags", "create_time"));
        assertTrue(columnExists("tags", "update_time"));
    }

    @Test
    @DisplayName("tb_change_request 补齐 BaseEntity 审计列（creator_id/updater_id/deleted_by/version）")
    void changeRequestAuditColumnsAdded() {
        assertTrue(columnExists("tb_change_request", "creator_id"), "tb_change_request 缺 creator_id");
        assertTrue(columnExists("tb_change_request", "updater_id"), "tb_change_request 缺 updater_id");
        assertTrue(columnExists("tb_change_request", "deleted_by"), "tb_change_request 缺 deleted_by");
        assertTrue(columnExists("tb_change_request", "version"), "tb_change_request 缺 version");
    }

    @Test
    @DisplayName("tb_change_request_approval 补齐审计列 + update_time")
    void approvalAuditColumnsAdded() {
        assertTrue(columnExists("tb_change_request_approval", "update_time"), "缺 update_time");
        assertTrue(columnExists("tb_change_request_approval", "creator_id"), "缺 creator_id");
        assertTrue(columnExists("tb_change_request_approval", "updater_id"), "缺 updater_id");
        assertTrue(columnExists("tb_change_request_approval", "version"), "缺 version");
    }

    @Test
    @DisplayName("tb_change_request_impact 补齐审计列 + update_time")
    void impactAuditColumnsAdded() {
        assertTrue(columnExists("tb_change_request_impact", "update_time"), "缺 update_time");
        assertTrue(columnExists("tb_change_request_impact", "creator_id"), "缺 creator_id");
        assertTrue(columnExists("tb_change_request_impact", "version"), "缺 version");
    }

    @Test
    @DisplayName("tb_task_dependency 补齐 update_time 列")
    void taskDependencyUpdateTimeAdded() {
        assertTrue(columnExists("tb_task_dependency", "update_time"), "tb_task_dependency 缺 update_time");
    }

    @Test
    @DisplayName("13 张子表均已补 organization_id 列")
    void allSubTablesHaveOrganizationId() {
        String[] subTables = {
            "tb_change_request", "tb_change_request_approval", "tb_change_request_impact",
            "tb_document_attachment", "tb_document_version",
            "tb_project_activity", "tb_project_member",
            "tb_task_activity", "tb_task_attachment", "tb_task_check_item",
            "tb_task_comment", "tb_task_dependency", "tb_task_time_tracking",
            "tb_user_role"
        };
        for (String table : subTables) {
            assertTrue(columnExists(table, "organization_id"),
                    table + " 缺 organization_id 列（租户隔离未补齐）");
        }
    }

    // ==================== 辅助方法 ====================

    private boolean tableExists(String tableName) {
        try {
            DatabaseMetaData meta = connection.getMetaData();
            try (ResultSet rs = meta.getTables(null, null, tableName.toUpperCase(), new String[]{"TABLE"})) {
                return rs.next();
            }
        } catch (Exception e) {
            return false;
        }
    }

    private boolean columnExists(String tableName, String columnName) {
        try {
            DatabaseMetaData meta = connection.getMetaData();
            try (ResultSet rs = meta.getColumns(null, null, tableName.toUpperCase(), columnName.toUpperCase())) {
                return rs.next();
            }
        } catch (Exception e) {
            return false;
        }
    }

    /**
     * 执行 SQL 脚本：按 ; 分割，跳过注释行（-- 开头）和空行。
     * H2 不支持 PostgreSQL 的某些语法（如部分索引 WHERE 子句），需兼容处理。
     */
    private static void executeSqlScript(Statement stmt, String script) throws Exception {
        // 移除注释行，按 ; 分割
        String cleaned = script.replaceAll("(?m)^\\s*--.*$", "");
        String[] statements = cleaned.split(";");
        for (String sql : statements) {
            String trimmed = sql.trim();
            if (trimmed.isEmpty()) {
                continue;
            }
            try {
                stmt.execute(trimmed);
            } catch (Exception e) {
                // 部分索引（CREATE INDEX ... WHERE）在 H2 可能报错，忽略索引创建失败不影响列结构断言
                if (trimmed.toUpperCase().startsWith("CREATE INDEX") || trimmed.toUpperCase().startsWith("CREATE UNIQUE INDEX")) {
                    continue;
                }
                throw new RuntimeException("执行失败: " + trimmed + "\n原因: " + e.getMessage(), e);
            }
        }
    }

    private static String readResource(String path) throws Exception {
        try (var is = V27DataConsistencyMigrationTest.class.getClassLoader().getResourceAsStream(path)) {
            if (is == null) {
                throw new IllegalStateException("资源不存在: " + path);
            }
            return new String(is.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8);
        }
    }
}
