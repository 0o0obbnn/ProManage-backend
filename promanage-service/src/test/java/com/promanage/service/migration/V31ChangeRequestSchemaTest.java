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
 * V2.0.31 变更请求 schema 对齐迁移测试（SP-1 Task 3 / D2-a 修复）。
 * <p>
 * 在 H2(PostgreSQL 模式) 上执行 V2.0.31 迁移，断言：
 * <ol>
 *   <li>tb_change_request 补齐 7 个业务列（impact_level/assignee_id/implementation_date/tags/submitted_at/implemented_at/closed_at）</li>
 *   <li>tb_change_request_approval 补齐 3 个业务列（approver_name/approval_step/approval_level）</li>
 * </ol>
 * 实体字段被 ChangeRequestController/SearchController/前端广泛使用，但 DB 缺列 → 写操作崩。
 * 策略 = 补 DB 列对齐实体（非删字段）。真 PG 验收延后 Task 7。
 * </p>
 */
class V31ChangeRequestSchemaTest {

    private static final String JDBC_URL = "jdbc:h2:mem:v31_cr_schema_test;MODE=PostgreSQL;DB_CLOSE_DELAY=-1";
    private static Connection connection;

    @BeforeAll
    static void runMigrations() throws Exception {
        connection = DriverManager.getConnection(JDBC_URL, "sa", "");
        try (Statement stmt = connection.createStatement()) {
            // 建最小父表 schema（仅 V2.0.31 要 ALTER 的表，不跑 baseline）
            stmt.execute("CREATE TABLE tb_change_request (id BIGINT PRIMARY KEY, deleted BOOLEAN DEFAULT FALSE)");
            stmt.execute("CREATE TABLE tb_change_request_approval (id BIGINT PRIMARY KEY, deleted BOOLEAN DEFAULT FALSE)");

            // 执行 V2.0.31 迁移
            String migration = readResource("db/migration/V2.0.31__align_change_request_schema.sql");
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
    @DisplayName("tb_change_request 补齐 7 个业务列")
    void changeRequestBusinessColumnsAdded() {
        String[] columns = {
            "IMPACT_LEVEL", "ASSIGNEE_ID", "IMPLEMENTATION_DATE", "TAGS",
            "SUBMITTED_AT", "IMPLEMENTED_AT", "CLOSED_AT"
        };
        for (String col : columns) {
            assertTrue(columnExists("tb_change_request", col), "tb_change_request 缺列: " + col);
        }
    }

    @Test
    @DisplayName("tb_change_request_approval 补齐 3 个业务列")
    void approvalBusinessColumnsAdded() {
        String[] columns = {"APPROVER_NAME", "APPROVAL_STEP", "APPROVAL_LEVEL"};
        for (String col : columns) {
            assertTrue(columnExists("tb_change_request_approval", col), "tb_change_request_approval 缺列: " + col);
        }
    }

    // ==================== 辅助方法 ====================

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
     */
    private static void executeSqlScript(Statement stmt, String script) throws Exception {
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
                throw new RuntimeException("执行失败: " + trimmed + "\n原因: " + e.getMessage(), e);
            }
        }
    }

    private static String readResource(String path) throws Exception {
        try (var is = V31ChangeRequestSchemaTest.class.getClassLoader().getResourceAsStream(path)) {
            if (is == null) {
                throw new IllegalStateException("资源不存在: " + path);
            }
            return new String(is.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8);
        }
    }
}
