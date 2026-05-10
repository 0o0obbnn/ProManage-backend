package com.promanage.infrastructure.tenant;

import com.baomidou.mybatisplus.extension.plugins.inner.InnerInterceptor;
import lombok.extern.slf4j.Slf4j;
import org.apache.ibatis.executor.Executor;
import org.apache.ibatis.mapping.BoundSql;
import org.apache.ibatis.mapping.MappedStatement;
import org.apache.ibatis.session.ResultHandler;
import org.apache.ibatis.session.RowBounds;

import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;

/**
 * Postgres RLS Interceptor
 * <p>
 * Sets the 'app.current_tenant' session variable in the Postgres connection
 * before executing any SQL. This enables Row Level Security (RLS) policies.
 * </p>
 *
 * @author ProManage Team
 * @since 2026-05-09
 */
@Slf4j
public class PostgresRlsInterceptor implements InnerInterceptor {

    @Override
    @SuppressWarnings("rawtypes")
    public void beforeQuery(Executor executor, MappedStatement ms, Object parameter, RowBounds rowBounds, ResultHandler resultHandler, BoundSql boundSql) throws SQLException {
        setTenantSessionVariable(executor);
    }

    @Override
    public void beforeUpdate(Executor executor, MappedStatement ms, Object parameter) throws SQLException {
        setTenantSessionVariable(executor);
    }

    private void setTenantSessionVariable(Executor executor) throws SQLException {
        Long tenantId = TenantContext.getTenantId();
        if (tenantId == null) {
            return;
        }

        Connection connection = executor.getTransaction().getConnection();
        try (Statement statement = connection.createStatement()) {
            // Set session variable for current transaction
            String sql = String.format("SET LOCAL app.current_tenant = '%d'", tenantId);
            statement.execute(sql);
            log.trace("Postgres session variable set: app.current_tenant = {}", tenantId);
        } catch (SQLException e) {
            log.error("Failed to set Postgres session variable for tenant: {}", tenantId, e);
            throw e;
        }
    }
}
