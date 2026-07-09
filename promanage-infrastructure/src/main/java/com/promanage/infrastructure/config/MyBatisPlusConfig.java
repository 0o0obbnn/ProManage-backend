package com.promanage.infrastructure.config;

import com.baomidou.mybatisplus.annotation.DbType;
import com.baomidou.mybatisplus.extension.plugins.MybatisPlusInterceptor;
import com.baomidou.mybatisplus.extension.plugins.inner.PaginationInnerInterceptor;
import com.baomidou.mybatisplus.extension.plugins.inner.TenantLineInnerInterceptor;
import com.baomidou.mybatisplus.extension.plugins.inner.OptimisticLockerInnerInterceptor;

import com.promanage.infrastructure.tenant.TenantContext;
import lombok.extern.slf4j.Slf4j;
import net.sf.jsqlparser.expression.Expression;
import net.sf.jsqlparser.expression.LongValue;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.transaction.annotation.EnableTransactionManagement;

import java.util.Arrays;
import java.util.List;

/**
 * MyBatis-Plus Configuration
 * <p>
 * Configures multi-tenant isolation and other plugins.
 * </p>
 */
@Slf4j
@Configuration
@EnableTransactionManagement
public class MyBatisPlusConfig {

    private static final String MISSING_TENANT_MESSAGE =
            "Tenant context is required for authenticated tenant-scoped queries";

    private static final List<String> TENANT_TABLES = Arrays.asList(
            "tb_project", "tb_user", "tb_role", "tb_permission",
            "tb_role_permission", "tb_notification",
            "tb_notification_rules", "tb_audit_log", "tb_license",
            "tb_usage_snapshot", "tb_user_event",
            "tb_security_policy",
            // M1 新增租户级表（文档域 + 测试域）
            "tb_document_folder", "tb_document_relation", "tb_document_anchor",
            "tb_document_edit_session", "tb_document_upload_session",
            "tb_test_plan", "tb_bug", "tb_bug_activity",
            // TD-02 已启用：核心业务表纳入租户隔离（ADR-0007 兑现）
            // 前置风险已全部解决：
            //   1. 多表 JOIN 查询已标记 @InterceptorIgnore（DocumentMapper/TaskMapper/TestExecutionMapper）
            //   2. SUPER_ADMIN 数据层绕过已实现（见下方 isSuperAdmin 检查）
            //   3. @InterceptorIgnore 机制可用（MyBatis-Plus 3.5.9 内置）
            "tb_document", "tb_task", "tb_test_case", "tb_test_execution", "tb_comment",
            // V2.0.27 子表租户隔离补齐（PR-2）：13 张子表 + tags 表
            // 前置条件：V2.0.27 迁移已为下列每张表补 organization_id 列并回填。
            // 变更域子表（从 tb_project / tb_change_request 回填 org_id）
            "tb_change_request", "tb_change_request_approval", "tb_change_request_impact",
            // 文档域子表（从 tb_document 回填 org_id）
            "tb_document_attachment", "tb_document_version",
            // 项目域子表（从 tb_project 回填 org_id）
            "tb_project_activity", "tb_project_member",
            // 任务域子表（从 tb_task 回填 org_id）
            "tb_task_activity", "tb_task_attachment", "tb_task_check_item",
            "tb_task_comment", "tb_task_dependency", "tb_task_time_tracking",
            // 用户角色关联表（从 tb_user 回填 org_id）
            "tb_user_role",
            // 标签表（从 tb_project 回填 org_id；全局标签 project_id 为 NULL 时 org_id 亦为 NULL）
            "tags"
    );

    @Bean
    public MybatisPlusInterceptor mybatisPlusInterceptor() {
        MybatisPlusInterceptor interceptor = new MybatisPlusInterceptor();

        // 1. Add MyBatis-Plus Tenant Interceptor (for SQL rewriting)
        TenantLineInnerInterceptor tenantInterceptor = new TenantLineInnerInterceptor(
            new com.baomidou.mybatisplus.extension.plugins.handler.TenantLineHandler() {
                @Override
                public Expression getTenantId() {
                    Long tenantId = TenantContext.getTenantId();
                    if (tenantId != null) {
                        return new LongValue(tenantId);
                    }
                    // TD-02: SUPER_ADMIN 无 tenantId 时不报错（允许跨租户访问）
                    if (isSuperAdmin()) {
                        log.debug("SUPER_ADMIN 无 tenant context，跳过租户过滤");
                        return new LongValue(0L);
                    }
                    if (isAuthenticatedPrincipal()) {
                        log.warn(MISSING_TENANT_MESSAGE);
                        throw new AccessDeniedException(MISSING_TENANT_MESSAGE);
                    }
                    return new LongValue(0L);
                }

                @Override
                public String getTenantIdColumn() {
                    return "organization_id";
                }

                @Override
                public boolean ignoreTable(String tableName) {
                    if (tableName == null) {
                        return true;
                    }
                    // TD-02: SUPER_ADMIN 跳过所有表的租户过滤（数据层跨租户绕过）
                    if (isSuperAdmin()) {
                        return true;
                    }
                    return !TENANT_TABLES.contains(tableName.toLowerCase());
                }
            }
        );
        interceptor.addInnerInterceptor(tenantInterceptor);
        interceptor.addInnerInterceptor(new PaginationInnerInterceptor(DbType.POSTGRE_SQL));
        interceptor.addInnerInterceptor(new OptimisticLockerInnerInterceptor());

        return interceptor;
    }

    private static boolean isAuthenticatedPrincipal() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        return authentication != null
                && authentication.isAuthenticated()
                && !(authentication instanceof AnonymousAuthenticationToken);
    }

    /**
     * TD-02: 检查当前认证主体是否为 SUPER_ADMIN。
     * <p>
     * SUPER_ADMIN 在数据层绕过租户隔离（ignoreTable 返回 true），
     * 允许跨租户访问所有数据。这与 @PreAuthorize("hasRole('SUPER_ADMIN')") 的授权层语义一致。
     * </p>
     */
    private static boolean isSuperAdmin() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !authentication.isAuthenticated()) {
            return false;
        }
        return authentication.getAuthorities().stream()
                .anyMatch(auth -> "ROLE_SUPER_ADMIN".equals(auth.getAuthority()));
    }
}
