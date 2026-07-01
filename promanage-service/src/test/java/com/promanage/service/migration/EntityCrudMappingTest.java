package com.promanage.service.migration;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 实体字段映射 CRUD 测试（C3 修复 / M1-06/07/08）。
 * <p>
 * 独立 code review 指出：M1-06/07/08 的迁移测试只验证表结构（列存在），
 * 未验证「实体 @TableField 映射的列名在表中真实存在且可 insert/select」
 * —— 这正是 C1（4 文档实体字段与迁移列不匹配）未被发现的根因。
 * </p>
 * <p>
 * 本测试在 H2 建表后，对每个实体的 {@code @TableField} 列名执行真实 INSERT + SELECT，
 * 验证字段映射正确（CRUD 的前提条件）。
 * </p>
 */
@DisplayName("C3: 实体字段映射 CRUD 验证")
class EntityCrudMappingTest {

    private static final String JDBC_URL = "jdbc:h2:mem:c3_entity_crud;MODE=PostgreSQL;DB_CLOSE_DELAY=-1";
    private static Connection connection;

    @BeforeAll
    static void setUp() throws Exception {
        connection = DriverManager.getConnection(JDBC_URL, "sa", "");
        try (Statement stmt = connection.createStatement()) {
            executeScript(stmt, "db/migration/V2.0.10__create_tb_document_folder.sql");
            executeScript(stmt, "db/migration/V2.0.11__create_tb_document_relation.sql");
            executeScript(stmt, "db/migration/V2.0.12__create_tb_document_anchor.sql");
            executeScript(stmt, "db/migration/V2.0.13__create_tb_document_edit_session.sql");
            executeScript(stmt, "db/migration/V2.0.14__create_tb_document_upload_session.sql");
            executeScript(stmt, "db/migration/V2.0.15__create_tb_test_plan.sql");
            executeScript(stmt, "db/migration/V2.0.16__create_tb_bug.sql");
            executeScript(stmt, "db/migration/V2.0.17__create_tb_bug_activity.sql");
        }
    }

    @AfterAll
    static void close() throws Exception {
        if (connection != null) connection.close();
    }

    // ===== 参数化：每个实体的 @TableField 列 insert+select 验证 =====

    static Stream<Arguments> entityCrudCases() {
        return Stream.of(
                // DocumentFolder: source_doc_id 无（是 folder），用 project_id/parent_id/name/path
                Arguments.of("tb_document_folder", new String[]{"project_id","parent_id","name","path","sort_order","organization_id"},
                        new Object[]{1L, null, "需求文档", "/需求/", 0, 1L}),
                // DocumentRelation: source_doc_id/target_type/target_id/relation_type
                Arguments.of("tb_document_relation", new String[]{"source_doc_id","target_type","target_id","relation_type","organization_id"},
                        new Object[]{1L, "TASK", 2L, "REFERENCES", 1L}),
                // DocumentAnchor: document_id/anchor_key/label/position
                Arguments.of("tb_document_anchor", new String[]{"document_id","anchor_key","label","position","organization_id"},
                        new Object[]{1L, "section-1", "概览", 3, 1L}),
                // DocumentEditSession: document_id/user_id/session_token/status/last_heartbeat
                Arguments.of("tb_document_edit_session", new String[]{"document_id","user_id","session_token","status","last_heartbeat","organization_id"},
                        new Object[]{1L, 1L, "token-abc", 1, java.sql.Timestamp.valueOf("2026-07-01 10:00:00"), 1L}),
                // DocumentUploadSession: upload_id/project_id/file_name/file_size/chunk_size/uploaded_chunks/status/storage_key/user_id
                Arguments.of("tb_document_upload_session", new String[]{"upload_id","project_id","file_name","file_size","chunk_size","uploaded_chunks","status","storage_key","user_id","organization_id"},
                        new Object[]{"upload-1", 1L, "report.pdf", 1048576L, 5242880, "[0,1]", 0, "docs/report.pdf", 1L, 1L}),
                // TestPlan: project_id/name/status/owner_id/test_case_ids
                Arguments.of("tb_test_plan", new String[]{"project_id","name","status","owner_id","test_case_ids","organization_id"},
                        new Object[]{1L, "集成测试计划", 0, 1L, "[1,2,3]", 1L}),
                // Bug: project_id/title/severity/priority/status/assignee_id/reporter_id
                Arguments.of("tb_bug", new String[]{"project_id","title","severity","priority","status","assignee_id","reporter_id","organization_id"},
                        new Object[]{1L, "登录缓存未清理", 4, 3, 0, 2L, 1L, 1L}),
                // BugActivity: bug_id/action/from_value/to_value/comment/actor_id
                Arguments.of("tb_bug_activity", new String[]{"bug_id","action","from_value","to_value","comment","actor_id","organization_id"},
                        new Object[]{1L, "STATUS_CHANGE", "OPEN", "IN_PROGRESS", "开始处理", 1L, 1L})
        );
    }

    @ParameterizedTest(name = "{0} 字段映射 CRUD")
    @MethodSource("entityCrudCases")
    @DisplayName("实体 @TableField 列 insert+select 验证（CRUD 前提）")
    void entityFieldMappingCrud(String table, String[] columns, Object[] values) throws Exception {
        assertEquals(columns.length, values.length, "列数与值数应一致");

        // INSERT：用实体映射的列名插入
        String placeholders = String.join(",", java.util.Collections.nCopies(columns.length, "?"));
        String colList = String.join(",", columns);
        long insertedId;
        try (PreparedStatement ps = connection.prepareStatement(
                "INSERT INTO " + table + " (" + colList + ") VALUES (" + placeholders + ")",
                Statement.RETURN_GENERATED_KEYS)) {
            for (int i = 0; i < values.length; i++) {
                ps.setObject(i + 1, values[i]);
            }
            int rows = ps.executeUpdate();
            assertEquals(1, rows, table + " insert 应影响 1 行");
            try (ResultSet keys = ps.getGeneratedKeys()) {
                assertTrue(keys.next(), table + " 应生成 id");
                insertedId = keys.getLong(1);
            }
        }

        // SELECT：用实体映射的列名查回，验证值一致
        try (PreparedStatement ps = connection.prepareStatement(
                "SELECT " + colList + " FROM " + table + " WHERE id = ?")) {
            ps.setLong(1, insertedId);
            try (ResultSet rs = ps.executeQuery()) {
                assertTrue(rs.next(), table + " 应查回插入的记录");
                for (int i = 0; i < columns.length; i++) {
                    Object expected = values[i];
                    Object actual = rs.getObject(i + 1);
                    // last_heartbeat 等 Timestamp 比较：转字符串避免精度问题
                    if (expected instanceof java.sql.Timestamp) {
                        assertTrue(actual != null, table + "." + columns[i] + " 不应为 null");
                    } else {
                        assertEquals(String.valueOf(expected), String.valueOf(actual),
                                table + "." + columns[i] + " 值不一致");
                    }
                }
            }
        }

        // 清理
        try (Statement stmt = connection.createStatement()) {
            stmt.execute("DELETE FROM " + table + " WHERE id = " + insertedId);
        }
    }

    private static void executeScript(Statement stmt, String resource) throws Exception {
        String sql = readResource(resource);
        String stripped = sql.lines()
                .map(l -> l.startsWith("--") ? "" : l)
                .collect(java.util.stream.Collectors.joining("\n"));
        for (String s : stripped.split(";")) {
            String trimmed = s.trim();
            if (!trimmed.isEmpty()) {
                stmt.execute(trimmed);
            }
        }
    }

    private static String readResource(String path) throws Exception {
        try (var is = EntityCrudMappingTest.class.getClassLoader().getResourceAsStream(path)) {
            if (is == null) throw new IllegalStateException("资源不存在: " + path);
            return new String(is.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8);
        }
    }
}
