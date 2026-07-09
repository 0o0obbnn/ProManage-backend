package com.promanage.service.migration;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Statement;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tag 实体 CRUD 字段映射测试（PR-2 / V2.0.27）。
 * <p>
 * V2.0.27 新建 {@code tags} 表（Tag 实体 extends BaseEntity）。
 * 本测试验证 Tag 实体的 {@code @TableField} 映射列名在表中真实存在且可 insert/select —— 这是
 * CRUD 的前提条件，也是 C3（EntityCrudMappingTest）模式的延续。
 * </p>
 * <p>
 * 重点覆盖 BaseEntity 继承字段（creator_id/updater_id/version/update_time）——这些列由 V2.0.27
 * 补齐到 change-request 三表，但对 tags 表是建表时即含。本测试确保 Tag 的 BaseEntity 字段映射正确。
 * </p>
 */
@DisplayName("PR-2: Tag 实体 @TableField 列 CRUD 验证")
class TagEntityCrudMappingTest {

    private static final String JDBC_URL = "jdbc:h2:mem:pr2_tag_crud;MODE=PostgreSQL;DB_CLOSE_DELAY=-1";
    private static Connection connection;

    @BeforeAll
    static void setUp() throws Exception {
        connection = DriverManager.getConnection(JDBC_URL, "sa", "");
        try (Statement stmt = connection.createStatement()) {
            // 只跑 V2.0.27 的 tags 建表部分（整个脚本中 tags 建表不依赖父表）
            executeScript(stmt, "db/migration/V2.0.27__fix_data_consistency_and_tenant_isolation.sql");
        }
    }

    @AfterAll
    static void close() throws Exception {
        if (connection != null) connection.close();
    }

    @Test
    @DisplayName("Tag 业务字段 + BaseEntity 审计列 insert+select 一致")
    void tagBusinessAndAuditFieldsCrud() throws Exception {
        // Tag 实体字段：name, color, description, project_id, usage_count, is_active
        // + BaseEntity: organization_id, deleted, creator_id, updater_id, version, create_time, update_time
        String[] columns = {
            "name", "color", "description", "project_id", "usage_count", "is_active",
            "organization_id", "deleted", "creator_id", "updater_id", "version"
        };
        Object[] values = {
            "技术文档", "#1890ff", "技术相关标签", 1L, 5, true,
            1L, false, 10L, 10L, 0L
        };

        assertEquals(columns.length, values.length);

        String placeholders = String.join(",", java.util.Collections.nCopies(columns.length, "?"));
        String colList = String.join(",", columns);
        long insertedId;
        try (PreparedStatement ps = connection.prepareStatement(
                "INSERT INTO tags (" + colList + ") VALUES (" + placeholders + ")",
                Statement.RETURN_GENERATED_KEYS)) {
            for (int i = 0; i < values.length; i++) {
                ps.setObject(i + 1, values[i]);
            }
            int rows = ps.executeUpdate();
            assertEquals(1, rows, "tags insert 应影响 1 行");
            try (ResultSet keys = ps.getGeneratedKeys()) {
                assertTrue(keys.next(), "应生成 id");
                insertedId = keys.getLong(1);
            }
        }

        // SELECT 验证值一致
        try (PreparedStatement ps = connection.prepareStatement(
                "SELECT " + colList + " FROM tags WHERE id = ?")) {
            ps.setLong(1, insertedId);
            try (ResultSet rs = ps.executeQuery()) {
                assertTrue(rs.next(), "应查回插入的记录");
                for (int i = 0; i < columns.length; i++) {
                    assertEquals(String.valueOf(values[i]), String.valueOf(rs.getObject(i + 1)),
                            "tags." + columns[i] + " 值不一致");
                }
            }
        }

        // 清理
        try (Statement stmt = connection.createStatement()) {
            stmt.execute("DELETE FROM tags WHERE id = " + insertedId);
        }
    }

    private static void executeScript(Statement stmt, String resource) throws Exception {
        String sql = readResource(resource);
        // 移除注释行，按 ; 分割
        String cleaned = sql.replaceAll("(?m)^\\s*--.*$", "");
        for (String s : cleaned.split(";")) {
            String trimmed = s.trim();
            if (trimmed.isEmpty()) continue;
            try {
                stmt.execute(trimmed);
            } catch (Exception e) {
                // 本测试只验证 tags 表；依赖父表的 ALTER/UPDATE/INDEX 语句在最小 schema 下会失败，
                // 属预期，跳过。仅 tags 的 CREATE TABLE 必须成功（不在跳过列表）。
                String upper = trimmed.toUpperCase().replaceAll("\\s+", " ");
                if (upper.startsWith("CREATE INDEX")
                        || upper.startsWith("CREATE UNIQUE INDEX")
                        || upper.startsWith("ALTER TABLE")
                        || upper.startsWith("UPDATE TB_")
                        || upper.startsWith("UPDATE TAGS")) {
                    continue;
                }
                throw new RuntimeException("执行失败: " + trimmed + "\n原因: " + e.getMessage(), e);
            }
        }
    }

    private static String readResource(String path) throws Exception {
        try (var is = TagEntityCrudMappingTest.class.getClassLoader().getResourceAsStream(path)) {
            if (is == null) throw new IllegalStateException("资源不存在: " + path);
            return new String(is.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8);
        }
    }
}
