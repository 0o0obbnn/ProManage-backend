package com.promanage.infrastructure.tenant;

/**
 * Tenant Context
 * <p>
 * ThreadLocal holder for the current tenant (organization) ID.
 * This context is populated by {@link TenantInterceptor} for each request
 * and used by {@link com.promanage.infrastructure.config.MyBatisPlusConfig}
 * to automatically inject tenant isolation conditions into SQL queries.
 * </p>
 * <p>
 * Usage:
 * </p>
 * <pre>{@code
 * // Get current tenant ID
 * Long tenantId = TenantContext.getTenantId();
 *
 * // Set tenant ID (typically done by interceptor)
 * TenantContext.setTenantId(123L);
 *
 * // Clear tenant ID (typically done after request completes)
 * TenantContext.clear();
 * }</pre>
 *
 * @author ProManage Team
 * @since 2026-05-09
 */
public final class TenantContext {

    private static final ThreadLocal<Long> TENANT_ID = new ThreadLocal<>();

    private TenantContext() {
        // Utility class - prevent instantiation
    }

    /**
     * Set the current tenant (organization) ID for this thread
     *
     * @param tenantId Tenant ID
     */
    public static void setTenantId(final Long tenantId) {
        TENANT_ID.set(tenantId);
    }

    /**
     * Get the current tenant (organization) ID for this thread
     *
     * @return Tenant ID, or null if not set
     */
    public static Long getTenantId() {
        return TENANT_ID.get();
    }

    /**
     * Check if a tenant ID is set for this thread
     *
     * @return true if tenant ID is set and not null
     */
    public static boolean hasTenantId() {
        return TENANT_ID.get() != null;
    }

    /**
     * Clear the tenant ID for this thread
     * Should be called at the end of request processing to prevent memory leaks
     */
    public static void clear() {
        TENANT_ID.remove();
    }

    /**
     * Get the tenant ID as a required value
     *
     * @return Tenant ID
     * @throws IllegalStateException if tenant ID is not set
     */
    public static Long requireTenantId() {
        final Long tenantId = TENANT_ID.get();
        if (tenantId == null) {
            throw new IllegalStateException("Tenant ID not set in current context");
        }
        return tenantId;
    }
}
