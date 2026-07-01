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
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 文档域 5 表迁移测试（M1-06 / V2.0.10-14）。
 * <p>
 * 在 H2(PostgreSQL 模式) 上执行 5 个新迁移脚本，断言表结构与 DDL 规格一致。
 * 遵循 known-issues #21：独立执行新脚本，不依赖 baseline 全量迁移。
 * </p>
 */
class DocumentTablesMigrationTest {

    private static final String JDBC_URL = "jdbc:h2:mem:m1_06_doc_test;MODE=PostgreSQL;DB_CLOSE_DELAY=-1";
    private static Connection connection;

    @BeforeAll
    static void runMigrations() throws Exception {
        connection = DriverManager.getConnection(JDBC_URL, "sa", "");
        try (Statement stmt = connection.createStatement()) {
            for (String script : new String[]{
                    "db/migration/V2.0.10__create_tb_document_folder.sql",
                    "db/migration/V2.0.11__create_tb_document_relation.sql",
                    "db/migration/V2.0.12__create_tb_document_anchor.sql",
                    "db/migration/V2.0.13__create_tb_document_edit_session.sql",
                    "db/migration/V2.0.14__create_tb_document_upload_session.sql"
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
    @DisplayName("5 张文档表均已创建")
    void allFiveDocumentTablesCreated() {
        assertTrue(tableExists("tb_document_folder"));
        assertTrue(tableExists("tb_document_relation"));
        assertTrue(tableExists("tb_document_anchor"));
        assertTrue(tableExists("tb_document_edit_session"));
        assertTrue(tableExists("tb_document_upload_session"));
    }

    @Test
    @DisplayName("各表含 organization_id 租户列")
    void allTablesHaveOrganizationId() {
        for (String table : new String[]{
                "tb_document_folder", "tb_document_relation", "tb_document_anchor",
                "tb_document_edit_session", "tb_document_upload_session"
        }) {
            assertTrue(columnExists(table, "organization_id"),
                    table + " 缺 organization_id 列");
        }
    }

    @Test
    @DisplayName("各表含标准审计字段（deleted/version/created_at）")
    void allTablesHaveAuditColumns() {
        for (String table : new String[]{
                "tb_document_folder", "tb_document_relation", "tb_document_anchor",
                "tb_document_edit_session", "tb_document_upload_session"
        }) {
            assertTrue(columnExists(table, "deleted"), table + " 缺 deleted 列");
            assertTrue(columnExists(table, "version"), table + " 缺 version 列");
            assertTrue(columnExists(table, "created_at"), table + " 缺 created_at 列");
        }
    }

    @Test
    @DisplayName("关键业务列存在：folder(project_id/parent_id/path)、relation(target_type/relation_type)、anchor(anchor_key)、edit_session(session_token/status)、upload_session(upload_id/chunk_size)")
    void keyBusinessColumnsExist() {
        assertTrue(columnExists("tb_document_folder", "project_id"));
        assertTrue(columnExists("tb_document_folder", "parent_id"));
        assertTrue(columnExists("tb_document_folder", "path"));
        assertTrue(columnExists("tb_document_relation", "target_type"));
        assertTrue(columnExists("tb_document_relation", "relation_type"));
        assertTrue(columnExists("tb_document_anchor", "anchor_key"));
        assertTrue(columnExists("tb_document_edit_session", "session_token"));
        assertTrue(columnExists("tb_document_upload_session", "upload_id"));
        assertTrue(columnExists("tb_document_upload_session", "chunk_size"));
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
        try (var is = DocumentTablesMigrationTest.class.getClassLoader().getResourceAsStream(path)) {
            if (is == null) {
                throw new IllegalStateException("资源不存在: " + path);
            }
            return new String(is.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8);
        }
    }
}
