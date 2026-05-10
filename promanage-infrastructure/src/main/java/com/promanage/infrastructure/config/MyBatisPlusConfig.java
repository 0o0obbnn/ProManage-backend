package com.promanage.infrastructure.config;

import com.baomidou.mybatisplus.extension.plugins.MybatisPlusInterceptor;
import com.baomidou.mybatisplus.extension.plugins.inner.TenantLineInnerInterceptor;
import com.promanage.infrastructure.tenant.PostgresRlsInterceptor;
import com.promanage.infrastructure.tenant.TenantContext;
import lombok.extern.slf4j.Slf4j;
import net.sf.jsqlparser.expression.Expression;
import net.sf.jsqlparser.expression.LongValue;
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

    private static final List<String> IGNORED_TABLES = Arrays.asList(
            "sys_user", "sys_role", "sys_permission", "sys_dict",
            "flyway_schema_history", "oauth_client_details"
    );

    @Bean
    public MybatisPlusInterceptor mybatisPlusInterceptor() {
        MybatisPlusInterceptor interceptor = new MybatisPlusInterceptor();

        // 1. Add Postgres RLS Interceptor (must be before SQL rewriting to set session variable)
        interceptor.addInnerInterceptor(new PostgresRlsInterceptor());

        // 2. Add MyBatis-Plus Tenant Interceptor (for SQL rewriting)
        TenantLineInnerInterceptor tenantInterceptor = new TenantLineInnerInterceptor(
            new com.baomidou.mybatisplus.extension.plugins.handler.TenantLineHandler() {
                @Override
                public Expression getTenantId() {
                    Long tenantId = TenantContext.getTenantId();
                    // Return current tenant ID, or 0 if not set (which should trigger RLS denial)
                    return new LongValue(tenantId != null ? tenantId : 0L);
                }

                @Override
                public String getTenantIdColumn() {
                    return "organization_id";
                }

                @Override
                public boolean ignoreTable(String tableName) {
                    return IGNORED_TABLES.contains(tableName);
                }
            }
        );
        interceptor.addInnerInterceptor(tenantInterceptor);

        return interceptor;
    }
}
