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
            "tb_test_plan", "tb_bug", "tb_bug_activity"
            // TODO M2+：遗留表 tb_document/tb_task/tb_test_case/tb_test_execution/tb_comment
            // 有 organization_id 但未纳入（纳入会改变现有查询行为，需评估回归后分批加入）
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
}
