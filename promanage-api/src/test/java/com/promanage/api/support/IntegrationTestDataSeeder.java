package com.promanage.api.support;

import java.util.List;
import org.springframework.cache.Cache;
import org.springframework.cache.CacheManager;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Component
public class IntegrationTestDataSeeder {

    public static final String PASSWORD = "CodexIt@2026";

    private static final long ORGANIZATION_ID = 0L;

    private static final List<String> ADMIN_PERMISSION_CODES = List.of(
            "project:read",
            "project:view",
            "project:create",
            "project:update",
            "project:delete",
            "permission:view",
            "permission:create",
            "permission:edit",
            "permission:delete",
            "permission:assign",
            "user:list",
            "user:view",
            "user:create",
            "user:update",
            "user:delete",
            "user:reset-password",
            "user:assign-role",
            "testcase:list",
            "testcase:view",
            "testcase:create",
            "testcase:update",
            "testcase:delete",
            "testcase:execute"
    );

    private final JdbcTemplate jdbcTemplate;
    private final PasswordEncoder passwordEncoder;
    private final CacheManager cacheManager;

    public IntegrationTestDataSeeder(
            JdbcTemplate jdbcTemplate,
            PasswordEncoder passwordEncoder,
            CacheManager cacheManager) {
        this.jdbcTemplate = jdbcTemplate;
        this.passwordEncoder = passwordEncoder;
        this.cacheManager = cacheManager;
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public SeededUsers seedUsers() {
        ensureOrganizationPresent();
        cleanupTestProjects();
        ensureRoleIdPresent(1L, "Project Admin", "ROLE_CODEX_IT_PROJECT_ADMIN_ID1");
        ensureRoleIdPresent(2L, "Default User", "ROLE_CODEX_IT_DEFAULT_USER_ID2");

        Long adminRoleId = upsertRole("Super Admin", "ROLE_SUPER_ADMIN");
        Long normalRoleId = upsertRole("Integration User", "ROLE_USER");
        Long projectMemberRoleId = upsertRole("Integration Project Member", "ROLE_CODEX_IT_PROJECT_MEMBER");

        List<Long> permissionIds = ADMIN_PERMISSION_CODES.stream()
                .map(this::upsertPermission)
                .toList();
        permissionIds.forEach(permissionId -> assignPermission(adminRoleId, permissionId));

        Long adminUserId = upsertUser(
                "codex_it_admin",
                "codex_it_admin@promanage.local",
                "Codex Integration Admin");
        replaceUserRoles(adminUserId, List.of(adminRoleId));

        Long normalUserId = upsertUser(
                "codex_it_normal",
                "codex_it_normal@promanage.local",
                "Codex Integration User");
        replaceUserRoles(normalUserId, List.of(normalRoleId));

        resetRoleSequence();
        clearCaches();

        return new SeededUsers(
                adminUserId,
                "codex_it_admin@promanage.local",
                PASSWORD,
                normalUserId,
                "codex_it_normal@promanage.local",
                PASSWORD,
                projectMemberRoleId);
    }

    private void ensureOrganizationPresent() {
        jdbcTemplate.update("""
                INSERT INTO tb_organization (
                    id, name, slug, description, logo_url, is_active, subscription_plan,
                    subscription_expires_at, settings, deleted_at, created_at, updated_at,
                    tenant_id, version, website_url, contact_email, deleted, deleted_by,
                    creator_id, updater_id
                )
                VALUES (
                    ?, 'Codex Integration Organization', 'codex-it',
                    'Organization used by integration tests', NULL, true, 'FREE',
                    NULL, '{}'::jsonb, NULL, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP,
                    ?, 1, NULL, 'codex_it_admin@promanage.local', false, NULL,
                    NULL, NULL
                )
                ON CONFLICT (id) DO UPDATE
                SET name = EXCLUDED.name,
                    slug = EXCLUDED.slug,
                    is_active = true,
                    subscription_plan = EXCLUDED.subscription_plan,
                    settings = EXCLUDED.settings,
                    deleted_at = NULL,
                    updated_at = CURRENT_TIMESTAMP,
                    tenant_id = EXCLUDED.tenant_id,
                    website_url = EXCLUDED.website_url,
                    contact_email = EXCLUDED.contact_email,
                    deleted = false,
                    deleted_by = NULL,
                    updater_id = NULL
                """, ORGANIZATION_ID, ORGANIZATION_ID);
    }

    private void cleanupTestProjects() {
        jdbcTemplate.update("""
                UPDATE tb_project_activity
                SET deleted = true,
                    deleted_by = NULL,
                    updated_at = CURRENT_TIMESTAMP
                WHERE project_id IN (
                    SELECT id
                    FROM tb_project
                    WHERE organization_id = ?
                      AND code LIKE 'IT\\_%' ESCAPE '\\'
                )
                """, ORGANIZATION_ID);

        jdbcTemplate.update("""
                UPDATE tb_project_member
                SET deleted = true,
                    deleted_by = NULL,
                    updated_at = CURRENT_TIMESTAMP
                WHERE project_id IN (
                    SELECT id
                    FROM tb_project
                    WHERE organization_id = ?
                      AND code LIKE 'IT\\_%' ESCAPE '\\'
                )
                """, ORGANIZATION_ID);

        jdbcTemplate.update("""
                UPDATE tb_project
                SET deleted = true,
                    deleted_by = NULL,
                    updated_at = CURRENT_TIMESTAMP
                WHERE organization_id = ?
                  AND code LIKE 'IT\\_%' ESCAPE '\\'
                  AND deleted = false
                """, ORGANIZATION_ID);
    }

    private void ensureRoleIdPresent(Long id, String roleName, String roleCode) {
        int updated = jdbcTemplate.update("""
                UPDATE tb_role
                SET deleted = false,
                    status = 0,
                    organization_id = ?,
                    update_time = CURRENT_TIMESTAMP,
                    updated_at = CURRENT_TIMESTAMP
                WHERE id = ?
                """, ORGANIZATION_ID, id);

        if (updated == 0) {
            jdbcTemplate.update("""
                    INSERT INTO tb_role (
                        id, role_name, role_code, description, sort, status, deleted,
                        organization_id, version, create_time, update_time, created_at, updated_at
                    )
                    VALUES (?, ?, ?, 'Integration test prerequisite role', ?, 0, false,
                            ?, 1, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)
                    ON CONFLICT (id) DO NOTHING
                    """, id, roleName, roleCode, id.intValue(), ORGANIZATION_ID);
        }
    }

    private Long upsertRole(String roleName, String roleCode) {
        return jdbcTemplate.queryForObject("""
                INSERT INTO tb_role (
                    role_name, role_code, description, sort, status, deleted,
                    organization_id, version, create_time, update_time, created_at, updated_at
                )
                VALUES (?, ?, 'Integration test role', 0, 0, false,
                        ?, 1, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)
                ON CONFLICT (role_code) DO UPDATE
                SET deleted = false,
                    status = 0,
                    organization_id = EXCLUDED.organization_id,
                    update_time = CURRENT_TIMESTAMP,
                    updated_at = CURRENT_TIMESTAMP
                RETURNING id
                """, Long.class, roleName, roleCode, ORGANIZATION_ID);
    }

    private Long upsertPermission(String permissionCode) {
        return jdbcTemplate.queryForObject("""
                INSERT INTO tb_permission (
                    permission_name, permission_code, type, url, method, parent_id, sort,
                    status, deleted, organization_id, version, create_time, update_time, created_at, updated_at
                )
                VALUES (?, ?, 'api', NULL, NULL, 0, 0,
                        0, false, ?, 1, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)
                ON CONFLICT (permission_code) DO UPDATE
                SET deleted = false,
                    status = 0,
                    organization_id = EXCLUDED.organization_id,
                    update_time = CURRENT_TIMESTAMP,
                    updated_at = CURRENT_TIMESTAMP
                RETURNING id
                """, Long.class, permissionCode, permissionCode, ORGANIZATION_ID);
    }

    private Long upsertUser(String username, String email, String realName) {
        return jdbcTemplate.queryForObject("""
                INSERT INTO tb_user (
                    username, password, email, real_name, status, deleted, organization_id,
                    version, create_time, update_time, created_at, updated_at
                )
                VALUES (?, ?, ?, ?, 1, false, ?,
                        1, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)
                ON CONFLICT (email) DO UPDATE
                SET username = EXCLUDED.username,
                    password = EXCLUDED.password,
                    real_name = EXCLUDED.real_name,
                    status = 1,
                    deleted = false,
                    organization_id = EXCLUDED.organization_id,
                    update_time = CURRENT_TIMESTAMP,
                    updated_at = CURRENT_TIMESTAMP
                RETURNING id
                """, Long.class, username, passwordEncoder.encode(PASSWORD), email, realName, ORGANIZATION_ID);
    }

    private void assignPermission(Long roleId, Long permissionId) {
        jdbcTemplate.update("""
                INSERT INTO tb_role_permission (
                    role_id, permission_id, create_time, organization_id, version, deleted,
                    created_at, updated_at
                )
                VALUES (?, ?, CURRENT_TIMESTAMP, ?, 1, false, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)
                ON CONFLICT (role_id, permission_id) DO UPDATE
                SET deleted = false,
                    organization_id = EXCLUDED.organization_id,
                    updated_at = CURRENT_TIMESTAMP
                """, roleId, permissionId, ORGANIZATION_ID);
    }

    private void replaceUserRoles(Long userId, List<Long> roleIds) {
        jdbcTemplate.update("DELETE FROM tb_user_role WHERE user_id = ?", userId);
        roleIds.forEach(roleId -> jdbcTemplate.update("""
                INSERT INTO tb_user_role (user_id, role_id, create_time)
                VALUES (?, ?, CURRENT_TIMESTAMP)
                ON CONFLICT (user_id, role_id) DO NOTHING
                """, userId, roleId));
    }

    private void resetRoleSequence() {
        jdbcTemplate.execute("""
                SELECT setval(
                    'tb_role_id_seq',
                    (SELECT GREATEST(COALESCE(MAX(id), 1), 1) FROM tb_role),
                    true
                )
                """);
    }

    private void clearCaches() {
        List.of(
                "users:id",
                "users:username",
                "users:email",
                "userRoles",
                "userPermissions",
                "permissions",
                "rolePermissions",
                "userPermissionCheck",
                "roles")
                .forEach(cacheName -> {
                    Cache cache = cacheManager.getCache(cacheName);
                    if (cache != null) {
                        cache.clear();
                    }
                });
    }

    public record SeededUsers(
            Long adminUserId,
            String adminEmail,
            String adminPassword,
            Long normalUserId,
            String normalEmail,
            String normalPassword,
            Long projectMemberRoleId) {
    }
}
