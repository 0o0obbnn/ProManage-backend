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
 * 缺陷域 2 表迁移测试（M1-08 / V2.0.16-17）。
 * <p>
 * 在 H2(PostgreSQL 模式) 上执行新迁移脚本，断言表结构与 DDL 规格一致。
 * 遵循 known-issues #21：独立执行新脚本，不依赖 baseline 全量迁移。
 * </p>
 */
class BugTablesMigrationTest {

    private static final String JDBC_URL = "jdbc:h2:mem:m1_08_bug_test;MODE=PostgreSQL;DB_CLOSE_DELAY=-1";
    private static Connection connection;

    @BeforeAll
    static void runMigrations() throws Exception {
        connection = DriverManager.getConnection(JDBC_URL, "sa", "");
        try (Statement stmt = connection.createStatement()) {
            for (String script : new String[]{
                    "db/migration/V2.0.16__create_tb_bug.sql",
                    "db/migration/V2.0.17__create_tb_bug_activity.sql"
            }) {
                stmt.execute(readResource(script));
            }
        }
    }

    @AfterAll
    static void close() throws Exception {
        if (connection != null) {
            connection.close();
        }
    }

    @Test
    @DisplayName("两张缺陷表均已创建")
    void bothBugTablesCreated() {
        assertTrue(tableExists("tb_bug"));
        assertTrue(tableExists("tb_bug_activity"));
    }

    @Test
    @DisplayName("tb_bug 含状态机/严重度/优先级等关键业务列")
    void bugKeyColumnsExist() {
        assertTrue(columnExists("tb_bug", "status"), "tb_bug 缺 status 列");
        assertTrue(columnExists("tb_bug", "severity"), "tb_bug 缺 severity 列");
        assertTrue(columnExists("tb_bug", "priority"), "tb_bug 缺 priority 列");
        assertTrue(columnExists("tb_bug", "project_id"), "tb_bug 缺 project_id 列");
        assertTrue(columnExists("tb_bug", "reporter_id"), "tb_bug 缺 reporter_id 列");
        assertTrue(columnExists("tb_bug", "assignee_id"), "tb_bug 缺 assignee_id 列");
    }

    @Test
    @DisplayName("tb_bug 含标准审计字段（deleted/version/created_at/organization_id）")
    void bugAuditColumnsExist() {
        assertTrue(columnExists("tb_bug", "deleted"), "tb_bug 缺 deleted 列");
        assertTrue(columnExists("tb_bug", "version"), "tb_bug 缺 version 列");
        assertTrue(columnExists("tb_bug", "created_at"), "tb_bug 缺 created_at 列");
        assertTrue(columnExists("tb_bug", "organization_id"), "tb_bug 缺 organization_id 列");
    }

    @Test
    @DisplayName("tb_bug_activity 含 bug_id/action/from_value/to_value/comment 等关键列")
    void activityKeyColumnsExist() {
        assertTrue(columnExists("tb_bug_activity", "bug_id"), "tb_bug_activity 缺 bug_id 列");
        assertTrue(columnExists("tb_bug_activity", "action"), "tb_bug_activity 缺 action 列");
        assertTrue(columnExists("tb_bug_activity", "from_value"), "tb_bug_activity 缺 from_value 列");
        assertTrue(columnExists("tb_bug_activity", "to_value"), "tb_bug_activity 缺 to_value 列");
        assertTrue(columnExists("tb_bug_activity", "comment"), "tb_bug_activity 缺 comment 列");
        assertTrue(columnExists("tb_bug_activity", "actor_id"), "tb_bug_activity 缺 actor_id 列");
        assertTrue(columnExists("tb_bug_activity", "created_at"), "tb_bug_activity 缺 created_at 列");
    }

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

    private static String readResource(String path) throws Exception {
        try (var is = BugTablesMigrationTest.class.getClassLoader().getResourceAsStream(path)) {
            if (is == null) {
                throw new IllegalStateException("资源不存在: " + path);
            }
            return new String(is.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8);
        }
    }
}
