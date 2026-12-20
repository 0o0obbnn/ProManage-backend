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
 * tb_job 迁移测试（M0-11）
 * <p>
 * 在 H2(PostgreSQL 模式) 上执行 V2.0.9 迁移脚本，断言 tb_job 表结构与 DDL 规格一致，
 * 唯一索引（job_id / 幂等键组合）生效。
 * </p>
 */
class JobMigrationTest {

    private static final String JDBC_URL = "jdbc:h2:mem:m0_11_job_test;MODE=PostgreSQL;DB_CLOSE_DELAY=-1";
    private static Connection connection;

    @BeforeAll
    static void runMigration() throws Exception {
        connection = DriverManager.getConnection(JDBC_URL, "sa", "");
        try (Statement stmt = connection.createStatement()) {
            stmt.execute(readResource("db/migration/V2.0.9__create_tb_job.sql"));
        }
    }

    @AfterAll
    static void close() throws Exception {
        if (connection != null) {
            connection.close();
        }
    }

    @Test
    @DisplayName("tb_job 表存在且列结构与 DDL 规格一致")
    void jobTableShouldMatchSpec() throws Exception {
        List<String> columns = columnNames("tb_job");
        assertTrue(columns.contains("ID"), "缺 id 列");
        assertTrue(columns.contains("JOB_ID"), "缺 job_id 列");
        assertTrue(columns.contains("TYPE"), "缺 type 列");
        assertTrue(columns.contains("STATUS"), "缺 status 列");
        assertTrue(columns.contains("PAYLOAD"), "缺 payload 列");
        assertTrue(columns.contains("PROGRESS"), "缺 progress 列");
        assertTrue(columns.contains("RESULT_REF"), "缺 result_ref 列");
        assertTrue(columns.contains("ERROR"), "缺 error 列");
        assertTrue(columns.contains("IDEMPOTENCY_KEY"), "缺 idempotency_key 列");
        assertTrue(columns.contains("CALLBACK_URL"), "缺 callback_url 列");
        assertTrue(columns.contains("SUBMITTER_ID"), "缺 submitter_id 列");
        assertTrue(columns.contains("ORGANIZATION_ID"), "缺 organization_id 列");
        assertTrue(columns.contains("CREATED_AT"), "缺 created_at 列");
        assertTrue(columns.contains("UPDATED_AT"), "缺 updated_at 列");
        assertTrue(columns.contains("STARTED_AT"), "缺 started_at 列");
        assertTrue(columns.contains("FINISHED_AT"), "缺 finished_at 列");
        assertEquals(16, columns.size(), "tb_job 列数应为 16，实际: " + columns);
    }

    @Test
    @DisplayName("tb_job 的 JOB_ID 唯一索引存在")
    void jobIdUniqueIndexShouldExist() throws Exception {
        try (Statement stmt = connection.createStatement()) {
            stmt.execute("INSERT INTO tb_job (job_id, type, status) VALUES ('job-001', 'EXPORT', 0)");
            boolean rejected = false;
            try {
                stmt.execute("INSERT INTO tb_job (job_id, type, status) VALUES ('job-001', 'EXPORT', 0)");
            } catch (java.sql.SQLException expected) {
                rejected = true;
            }
            assertTrue(rejected, "重复 job_id 应被唯一索引拒绝");
        }
    }

    @Test
    @DisplayName("幂等键组合唯一索引：(submitter_id, type, idempotency_key)")
    void idempotencyKeyCompoundUniqueIndexShouldExist() throws Exception {
        try (Statement stmt = connection.createStatement()) {
            // 相同 (submitter, type, key) 应冲突
            stmt.execute("INSERT INTO tb_job (job_id, type, status, submitter_id, idempotency_key) "
                    + "VALUES ('j-1', 'EXPORT', 0, 100, 'idem-A')");
            boolean rejected = false;
            try {
                stmt.execute("INSERT INTO tb_job (job_id, type, status, submitter_id, idempotency_key) "
                        + "VALUES ('j-2', 'EXPORT', 0, 100, 'idem-A')");
            } catch (java.sql.SQLException expected) {
                rejected = true;
            }
            assertTrue(rejected, "相同 (submitter,type,key) 应被幂等唯一索引拒绝");
        }
    }

    @Test
    @DisplayName("幂等键为 NULL 的记录不互相冲突（可重复提交无幂等键的作业）")
    void nullIdempotencyKeyShouldNotConflict() throws Exception {
        try (Statement stmt = connection.createStatement()) {
            stmt.execute("INSERT INTO tb_job (job_id, type, status, submitter_id, idempotency_key) "
                    + "VALUES ('n-1', 'EXPORT', 0, 100, NULL)");
            // 第二条同样无幂等键，不应冲突
            assertDoesNotThrowSql(() -> stmt.execute(
                    "INSERT INTO tb_job (job_id, type, status, submitter_id, idempotency_key) "
                            + "VALUES ('n-2', 'EXPORT', 0, 100, NULL)"));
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

    private void assertDoesNotThrowSql(SqlAction action) throws Exception {
        action.run(); // 不抛即通过
    }

    @FunctionalInterface
    private interface SqlAction {
        void run() throws Exception;
    }

    private static String readResource(String path) throws IOException {
        try (InputStream is = JobMigrationTest.class.getClassLoader().getResourceAsStream(path)) {
            if (is == null) {
                throw new IOException("迁移脚本未找到: " + path);
            }
            return new String(is.readAllBytes(), StandardCharsets.UTF_8);
        }
    }
}
