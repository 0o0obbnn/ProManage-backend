package com.promanage.service.migration;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 组织表重命名迁移测试（M1-03 / V2.0.19）。
 * <p>
 * V2.0.19 用 PG 特有语法（DO $$、::regclass），H2 无法执行全脚本。
 * 按 known-issues #21（方案 A），本测试做迁移脚本内容契约断言 + 回滚脚本存在性。
 * Entity @TableName / Mapper 原生 SQL 的零残留由全量集成测试间接保证（编译期 + 运行期）。
 * 生产 PostgreSQL 的真实执行由部署环境验证。
 * </p>
 */
@DisplayName("M1-03 组织表重命名迁移")
class OrganizationRenameTest {

    // SP-1: 回滚脚本已按 NEW-1 策略从 db/migration/ 移至 db/reverse/(不进 Flyway 自动迁移路径)
    private static final String MIGRATION = "db/migration/V2.0.19__rename_organization_table.sql";
    private static final String ROLLBACK = "db/reverse/V2.0.19__rename_organization_table_rollback.sql";

    @Test
    @DisplayName("迁移脚本含 9 步关键操作")
    void migrationContainsKeySteps() throws Exception {
        String sql = readResource(MIGRATION);
        assertNotNull(sql, "迁移脚本必须存在");
        // Step 1: 重命名主表
        assertTrue(sql.contains("RENAME TO tb_organization"), "缺主表重命名");
        // Step 2: 序列重命名 + 默认值重绑
        assertTrue(sql.contains("organizations_id_seq RENAME TO tb_organization_id_seq"), "缺序列重命名");
        assertTrue(sql.contains("nextval('tb_organization_id_seq')"), "缺序列默认值重绑");
        // Step 3-5: 约束重命名（pkey/slug_key/chk）
        assertTrue(sql.contains("organizations_pkey"), "缺主键约束处理");
        assertTrue(sql.contains("organizations_slug_key"), "缺唯一约束处理");
        assertTrue(sql.contains("chk_org_slug_format"), "缺 CHECK 约束处理");
        // Step 6: 审计表 FK repoint
        assertTrue(sql.contains("fk_org_audit_organization"), "缺审计表 FK 处理");
        assertTrue(sql.contains("REFERENCES public.tb_organization(id)"), "缺 FK 重指向 tb_organization");
        // Step 7: 索引重命名
        assertTrue(sql.contains("idx_org_deleted"), "缺索引重命名");
        // Step 8: 软删回填确认
        assertTrue(sql.contains("deleted_at IS NOT NULL") && sql.contains("SET deleted = true"),
                "缺软删回填确认");
    }

    @Test
    @DisplayName("回滚脚本存在且含关键逆操作")
    void rollbackScriptExists() throws Exception {
        String sql = readResource(ROLLBACK);
        assertNotNull(sql, "回滚脚本必须存在");
        assertTrue(sql.contains("tb_organization") && sql.contains("organizations"),
                "回滚脚本应含 tb_organization → organizations 逆操作");
    }

    private static String readResource(String path) throws Exception {
        try (var is = OrganizationRenameTest.class.getClassLoader().getResourceAsStream(path)) {
            if (is == null) return null;
            return new String(is.readAllBytes(), StandardCharsets.UTF_8);
        }
    }
}
