package com.promanage.service.migration;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.Statement;

import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * tb_test_plan 迁移测试（M1-07 / V2.0.15）。
 */
class TestPlanMigrationTest {

    private static final String JDBC_URL = "jdbc:h2:mem:m1_07_test_plan;MODE=PostgreSQL;DB_CLOSE_DELAY=-1";
    private static Connection connection;

    @BeforeAll
    static void runMigration() throws Exception {
        connection = DriverManager.getConnection(JDBC_URL, "sa", "");
        try (Statement stmt = connection.createStatement()) {
            stmt.execute(readResource("db/migration/V2.0.15__create_tb_test_plan.sql"));
        }
    }

    @AfterAll
    static void close() throws Exception {
        if (connection != null) connection.close();
    }

    @Test
    @DisplayName("tb_test_plan 表创建成功")
    void tableCreated() {
        assertTrue(tableExists("tb_test_plan"));
    }

    @Test
    @DisplayName("关键业务列存在：project_id/name/status/owner_id/test_case_ids/organization_id")
    void keyColumnsExist() {
        assertTrue(columnExists("tb_test_plan", "project_id"));
        assertTrue(columnExists("tb_test_plan", "name"));
        assertTrue(columnExists("tb_test_plan", "status"));
        assertTrue(columnExists("tb_test_plan", "owner_id"));
        assertTrue(columnExists("tb_test_plan", "test_case_ids"));
        assertTrue(columnExists("tb_test_plan", "organization_id"));
    }

    private boolean tableExists(String t) {
        try (var rs = connection.getMetaData().getTables(null, null, t.toUpperCase(), new String[]{"TABLE"})) {
            return rs.next();
        } catch (Exception e) { return false; }
    }

    private boolean columnExists(String t, String c) {
        try (var rs = connection.getMetaData().getColumns(null, null, t.toUpperCase(), c.toUpperCase())) {
            return rs.next();
        } catch (Exception e) { return false; }
    }

    private static String readResource(String path) throws Exception {
        try (var is = TestPlanMigrationTest.class.getClassLoader().getResourceAsStream(path)) {
            if (is == null) throw new IllegalStateException("资源不存在: " + path);
            return new String(is.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8);
        }
    }
}
