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
 * 事件 Outbox/Consumed 迁移测试（M0-08）
 * <p>
 * 在 H2(PostgreSQL 模式) 上执行 V2.0.7 / V2.0.8 迁移脚本，
 * 断言 tb_event_outbox / tb_event_consumed 表存在且列结构与 DDL 规格一致。
 * </p>
 * <p>
 * 注：本测试聚焦 M0-08 新增迁移。baseline(V2.0.0) 的 H2 兼容性属独立历史问题，
 * 不在本卡范围；因此本测试直接执行两个新脚本而非走完整 Flyway 链。
 * </p>
 */
class OutboxMigrationTest {

    private static final String JDBC_URL = "jdbc:h2:mem:m0_08_outbox_test;MODE=PostgreSQL;DB_CLOSE_DELAY=-1";
    private static Connection connection;

    @BeforeAll
    static void runMigrations() throws Exception {
        connection = DriverManager.getConnection(JDBC_URL, "sa", "");
        try (Statement stmt = connection.createStatement()) {
            stmt.execute(readResource("db/migration/V2.0.7__create_tb_event_outbox.sql"));
            stmt.execute(readResource("db/migration/V2.0.8__create_tb_event_consumed.sql"));
        }
    }

    @AfterAll
    static void close() throws Exception {
        if (connection != null) {
            connection.close();
        }
    }

    @Test
    @DisplayName("tb_event_outbox 表存在且列结构与 DDL 规格一致")
    void eventOutboxTableShouldMatchSpec() throws Exception {
        List<String> columns = columnNames("tb_event_outbox");
        assertTrue(columns.contains("ID"), "缺 id 列");
        assertTrue(columns.contains("EVENT_ID"), "缺 event_id 列");
        assertTrue(columns.contains("AGGREGATE_TYPE"), "缺 aggregate_type 列");
        assertTrue(columns.contains("AGGREGATE_ID"), "缺 aggregate_id 列");
        assertTrue(columns.contains("EVENT_TYPE"), "缺 event_type 列");
        assertTrue(columns.contains("PAYLOAD"), "缺 payload 列");
        assertTrue(columns.contains("STATUS"), "缺 status 列");
        assertTrue(columns.contains("RETRY_COUNT"), "缺 retry_count 列");
        assertTrue(columns.contains("NEXT_RETRY_AT"), "缺 next_retry_at 列");
        assertTrue(columns.contains("ORGANIZATION_ID"), "缺 organization_id 列");
        assertTrue(columns.contains("CREATED_AT"), "缺 created_at 列");
        assertTrue(columns.contains("UPDATED_AT"), "缺 updated_at 列");
        assertEquals(12, columns.size(), "tb_event_outbox 列数应为 12，实际: " + columns);
    }

    @Test
    @DisplayName("tb_event_consumed 表存在且列结构与 DDL 规格一致")
    void eventConsumedTableShouldMatchSpec() throws Exception {
        List<String> columns = columnNames("tb_event_consumed");
        assertTrue(columns.contains("EVENT_ID"), "缺 event_id 列");
        assertTrue(columns.contains("CONSUMER"), "缺 consumer 列");
        assertTrue(columns.contains("CONSUMED_AT"), "缺 consumed_at 列");
        assertEquals(3, columns.size(), "tb_event_consumed 列数应为 3，实际: " + columns);
    }

    @Test
    @DisplayName("tb_event_consumed 复合主键为 (EVENT_ID, CONSUMER)")
    void eventConsumedPrimaryKeyShouldBeCompound() throws Exception {
        List<String> pkColumns = primaryKeyColumns("tb_event_consumed");
        assertTrue(pkColumns.contains("EVENT_ID"), "主键应含 EVENT_ID");
        assertTrue(pkColumns.contains("CONSUMER"), "主键应含 CONSUMER");
        assertEquals(2, pkColumns.size(), "复合主键应为 2 列");
    }

    @Test
    @DisplayName("tb_event_outbox 的 EVENT_ID 唯一索引存在")
    void eventOutboxEventIdUniqueIndexShouldExist() throws Exception {
        try (Statement stmt = connection.createStatement()) {
            stmt.execute("INSERT INTO tb_event_outbox (event_id, aggregate_type, aggregate_id, event_type, payload, status) "
                    + "VALUES ('evt-001', 'TestAgg', 1, 'test.created', '{}', 0)");
            boolean constraintRejected = false;
            try {
                stmt.execute("INSERT INTO tb_event_outbox (event_id, aggregate_type, aggregate_id, event_type, payload, status) "
                        + "VALUES ('evt-001', 'TestAgg', 2, 'dup', '{}', 0)");
            } catch (java.sql.SQLException expected) {
                constraintRejected = true;
            }
            assertTrue(constraintRejected, "重复 event_id 应被唯一索引拒绝");
        }
    }

    @Test
    @DisplayName("tb_event_outbox 可插入并查询记录（基础 CRUD 可用）")
    void eventOutboxShouldSupportInsertAndQuery() throws Exception {
        try (Statement stmt = connection.createStatement()) {
            stmt.execute("INSERT INTO tb_event_outbox (event_id, aggregate_type, aggregate_id, event_type, payload, status, organization_id) "
                    + "VALUES ('evt-crud', 'Task', 42, 'task.created', '{\"id\":42}', 0, 1)");
            try (ResultSet rs = stmt.executeQuery("SELECT event_type, status, organization_id FROM tb_event_outbox WHERE event_id = 'evt-crud'")) {
                assertTrue(rs.next());
                assertEquals("task.created", rs.getString("event_type"));
                assertEquals(0, rs.getInt("status"));
                assertEquals(1, rs.getLong("organization_id"));
            }
        }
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

    private List<String> primaryKeyColumns(String tableName) throws Exception {
        DatabaseMetaData meta = connection.getMetaData();
        List<String> pk = new ArrayList<>();
        try (ResultSet rs = meta.getPrimaryKeys(null, null, tableName.toUpperCase())) {
            while (rs.next()) {
                pk.add(rs.getString("COLUMN_NAME").toUpperCase());
            }
        }
        return pk;
    }

    private static String readResource(String path) throws IOException {
        try (InputStream is = OutboxMigrationTest.class.getClassLoader().getResourceAsStream(path)) {
            if (is == null) {
                throw new IOException("迁移脚本未找到: " + path);
            }
            return new String(is.readAllBytes(), StandardCharsets.UTF_8);
        }
    }
}
