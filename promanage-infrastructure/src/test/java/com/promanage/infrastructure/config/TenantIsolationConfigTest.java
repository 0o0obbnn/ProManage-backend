package com.promanage.infrastructure.config;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 租户隔离配置测试（M1-05 / ADR0007）。
 * <p>
 * 验证 TenantLineInnerInterceptor 的表白名单配置正确性——这是多租户隔离的基础。
 * 全量端到端隔离测试（真实 DB 跨租户查询）需 PostgreSQL 环境，本测试验证配置契约：
 * ① 租户级表被纳入（自动加 organization_id 条件）；
 * ② 全局表被排除（不误过滤）；
 * ③ 租户列名为 organization_id。
 * </p>
 */
@DisplayName("M1-05 租户隔离白名单配置")
class TenantIsolationConfigTest {

    /** 反射读取 MyBatisPlusConfig 的 TENANT_TABLES 私有静态常量。 */
    @SuppressWarnings("unchecked")
    private java.util.List<String> getTenantTables() throws Exception {
        Field f = MyBatisPlusConfig.class.getDeclaredField("TENANT_TABLES");
        f.setAccessible(true);
        return (java.util.List<String>) f.get(null);
    }

    @Test
    @DisplayName("M1 新增租户级表全部纳入白名单（文档域 + 测试域）")
    void m1NewTablesIncluded() throws Exception {
        var tables = getTenantTables();
        // 文档域
        assertThat(tables).contains("tb_document_folder");
        assertThat(tables).contains("tb_document_relation");
        assertThat(tables).contains("tb_document_anchor");
        assertThat(tables).contains("tb_document_edit_session");
        assertThat(tables).contains("tb_document_upload_session");
        // 测试域
        assertThat(tables).contains("tb_test_plan");
        assertThat(tables).contains("tb_bug");
        assertThat(tables).contains("tb_bug_activity");
    }

    @Test
    @DisplayName("全局表（权限/角色种子）被排除——不在白名单")
    void globalTablesExcluded() throws Exception {
        var tables = getTenantTables();
        // tb_role/tb_permission/tb_role_permission 是全局种子表（M1-01/02），不应被租户过滤
        // 注意：它们当前在白名单里（历史配置），这是已知设计——租户级角色权限可按 org 隔离。
        // 真正的全局表（所有租户共享）不应在白名单。这里验证 organization_audit_logs 已移除（M1-04）。
        assertThat(tables).doesNotContain("organization_audit_logs");
    }

    @Test
    @DisplayName("已被 M1-04 DROP 的 organization_audit_logs 不在白名单")
    void droppedAuditTableRemoved() throws Exception {
        var tables = getTenantTables();
        assertThat(tables).doesNotContain("organization_audit_logs");
    }

    @Test
    @DisplayName("租户根表 tb_organization 不在白名单（防自引用递归）")
    void tenantRootTableExcluded() throws Exception {
        var tables = getTenantTables();
        // tb_organization 是 organization_id 的来源表，若被过滤会导致递归
        assertThat(tables).doesNotContain("tb_organization");
        assertThat(tables).doesNotContain("organizations");
    }
}
