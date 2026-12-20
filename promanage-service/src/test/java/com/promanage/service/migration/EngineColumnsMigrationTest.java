package com.promanage.service.migration;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 测试表前瞻字段迁移测试（M1-09）
 * <p>
 * 在 H2(PostgreSQL 模式) 上执行 V2.0.18 迁移脚本，断言 ADR0008 预留的前瞻字段
 * 已正确添加到 tb_test_execution / tb_test_case。
 * </p>
 * <p>
 * 注：本测试聚焦 M1-09 的 ALTER 迁移。baseline(V2.0.0) 因含 ::regclass / public. 前缀
 * 等 H2 不兼容语法（known-issues #21），无法直接执行；故此处仅建立最小桩表（仅 id 列）
 * 以验证 ALTER ... ADD COLUMN IF NOT EXISTS 语句在 H2 上可运行且产出正确列。
 * </p>
 */
class EngineColumnsMigrationTest {

    private static final String JDBC_URL = "jdbc:h2:mem:m1_09_engine_columns;MODE=PostgreSQL;DB_CLOSE_DELAY=-1";
    private static Connection connection;

    @BeforeAll
    static void setUp() throws Exception {
        connection = DriverManager.getConnection(JDBC_URL, "sa", "");
        try (Statement stmt = connection.createStatement()) {
            // 最小桩表：baseline 中真实表含 H2 不兼容语法（::regclass / public.），
            // 本测试仅验证 ALTER 增列，故仅需被改动的表存在即可。
            stmt.execute("CREATE TABLE IF NOT EXISTS tb_test_execution (id bigint NOT NULL)");
            stmt.execute("CREATE TABLE IF NOT EXISTS tb_test_case (id bigint NOT NULL)");
            // 执行被测迁移脚本（含 ADD COLUMN IF NOT EXISTS）
            stmt.execute(readResource("db/migration/V2.0.18__add_engine_columns.sql"));
        }
    }

    @AfterAll
    static void close() throws Exception {
        if (connection != null) {
            connection.close();
        }
    }

    @Test
    @DisplayName("tb_test_execution 增加 5 个 ADR0008 前瞻字段")
    void testExecutionShouldHaveEngineColumns() throws Exception {
        List<String> columns = columnNames("tb_test_execution");
        assertTrue(columns.contains("ENGINE_TYPE"), "缺 engine_type 列");
        assertTrue(columns.contains("SOURCE"), "缺 source 列");
        assertTrue(columns.contains("REVIEW_STATUS"), "缺 review_status 列");
        assertTrue(columns.contains("RESULT_JSON"), "缺 result_json 列");
        assertTrue(columns.contains("ARTIFACT_REF"), "缺 artifact_ref 列");
    }

    @Test
    @DisplayName("tb_test_case 增加 3 个 ADR0008 前瞻字段")
    void testCaseShouldHaveEngineColumns() throws Exception {
        List<String> columns = columnNames("tb_test_case");
        assertTrue(columns.contains("SOURCE"), "缺 source 列");
        assertTrue(columns.contains("REVIEW_STATUS"), "缺 review_status 列");
        assertTrue(columns.contains("ENGINE_TYPE"), "缺 engine_type 列");
    }

    @Test
    @DisplayName("新列默认值保持旧数据语义（source=HUMAN, review_status=APPROVED, engine_type=MANUAL）")
    void newColumnsShouldHaveSafeDefaults() throws Exception {
        try (Statement stmt = connection.createStatement()) {
            stmt.execute("INSERT INTO tb_test_execution (id) VALUES (1)");
            stmt.execute("INSERT INTO tb_test_case (id) VALUES (1)");
            try (ResultSet rs = stmt.executeQuery(
                    "SELECT engine_type, source, review_status FROM tb_test_execution WHERE id = 1")) {
                assertTrue(rs.next());
                assertEquals("MANUAL", rs.getString("engine_type"), "engine_type 默认值应为 MANUAL");
                assertEquals("HUMAN", rs.getString("source"), "source 默认值应为 HUMAN");
                assertEquals("APPROVED", rs.getString("review_status"), "review_status 默认值应为 APPROVED");
            }
            try (ResultSet rs = stmt.executeQuery(
                    "SELECT source, review_status, engine_type FROM tb_test_case WHERE id = 1")) {
                assertTrue(rs.next());
                assertEquals("HUMAN", rs.getString("source"), "source 默认值应为 HUMAN");
                assertEquals("APPROVED", rs.getString("review_status"), "review_status 默认值应为 APPROVED");
                assertEquals("MANUAL", rs.getString("engine_type"), "engine_type 默认值应为 MANUAL");
            }
        }
    }

    @Test
    @DisplayName("迁移脚本可重复执行（ADD COLUMN IF NOT EXISTS 幂等）")
    void migrationShouldBeIdempotent() throws Exception {
        try (Statement stmt = connection.createStatement()) {
            // 再次执行不应抛异常（IF NOT EXISTS 保护）
            stmt.execute(readResource("db/migration/V2.0.18__add_engine_columns.sql"));
        }
        // 列数不变，幂等
        assertEquals(6, columnNames("tb_test_execution").size(), "重复执行后 tb_test_execution 列数应不变");
        assertEquals(4, columnNames("tb_test_case").size(), "重复执行后 tb_test_case 列数应不变");
    }

    private List<String> columnNames(String tableName) throws Exception {
        DatabaseMetaData meta = connection.getMetaData();
        List<String> cols = new ArrayList<>();
        try (ResultSet rs = meta.getColumns(null, null, tableName.toUpperCase(), null)) {
            while (rs.next()) {
                cols.add(rs.getString("COLUMN_NAME").toUpperCase());
            }
        }
        return cols;
    }

    private static String readResource(String path) throws IOException {
        try (InputStream is = EngineColumnsMigrationTest.class.getClassLoader().getResourceAsStream(path)) {
            if (is == null) {
                throw new IOException("迁移脚本未找到: " + path);
            }
            return new String(is.readAllBytes(), StandardCharsets.UTF_8);
        }
    }
}
