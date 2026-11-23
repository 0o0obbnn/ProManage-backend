package com.promanage.api.integration;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.promanage.ProManageApplication;
import com.promanage.infrastructure.security.JwtTokenProvider;
import com.promanage.service.impl.ActiveMetricsScheduler;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.cache.Cache;
import org.springframework.cache.CacheManager;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(
        classes = ProManageApplication.class,
        properties = {
                "jwt.secret=PFsVJYAL9RNzW7fSzT/0ZouHMzJbFzNF1MKBLfgFRFQKOfx9Voa8zh+GwekCl2/npFQypKPvZzBShHJ47klfEQ==",
                "promanage.security.jwt.secret=PFsVJYAL9RNzW7fSzT/0ZouHMzJbFzNF1MKBLfgFRFQKOfx9Voa8zh+GwekCl2/npFQypKPvZzBShHJ47klfEQ==",
                "mybatis-plus.global-config.db-config.logic-delete-value=true",
                "mybatis-plus.global-config.db-config.logic-not-delete-value=false",
                "promanage.security.rate-limit.enabled=false",
                "spring.task.scheduling.enabled=false"
        }
)
@AutoConfigureMockMvc
@ActiveProfiles("test")
@DisplayName("租户隔离端到端回归测试")
@EnabledIfSystemProperty(named = "run.integration.tests", matches = "true")
class TenantIsolationE2ETest {

    private static final Long ORG_A = 1L;
    private static final Long ORG_B = 2L;
    private static final Long ALICE_ID = 101L;
    private static final Long BOB_ID = 201L;
    private static final String PASSWORD = "TenantPass@123";
    private static final String ORG_A_PROJECT = "Org A Visible Project";
    private static final String ORG_B_PROJECT = "Org B Hidden Project";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JwtTokenProvider jwtTokenProvider;

    @Autowired
    private CacheManager cacheManager;

    @MockitoBean
    private RedisTemplate<String, String> redisTemplate;

    @MockitoBean
    private ActiveMetricsScheduler activeMetricsScheduler;

    @BeforeEach
    void setUpTenantData() {
        resetSchema();
        clearCaches();

        String passwordHash = passwordEncoder.encode(PASSWORD);
        jdbcTemplate.update("""
                INSERT INTO tb_user (
                    id, username, password, email, phone, status, real_name,
                    organization_id, created_at, updated_at, deleted, creator_id, updater_id, version
                ) VALUES
                    (?, 'alice', ?, 'alice@orga.test', '13800000001', 1, 'Alice Org A',
                     ?, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, false, 0, 0, 1),
                    (?, 'bob', ?, 'bob@orgb.test', '13800000002', 1, 'Bob Org B',
                     ?, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, false, 0, 0, 1)
                """, ALICE_ID, passwordHash, ORG_A, BOB_ID, passwordHash, ORG_B);

        jdbcTemplate.update("""
                INSERT INTO tb_role (
                    id, role_name, role_code, description, sort, status, organization_id,
                    created_at, updated_at, deleted, creator_id, updater_id, version
                ) VALUES (
                    501, 'Tenant User', 'USER', 'Tenant-scoped user role', 1, 0, 0,
                    CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, false, 0, 0, 1
                )
                """);
        jdbcTemplate.update("""
                INSERT INTO tb_permission (
                    id, permission_name, permission_code, type, url, method, parent_id, sort,
                    status, organization_id, created_at, updated_at, deleted, creator_id, updater_id, version
                ) VALUES (
                    601, 'Read Projects', 'project:read', 'api', '/api/v1/projects', 'GET', 0, 1,
                    0, 0, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, false, 0, 0, 1
                )
                """);
        jdbcTemplate.update("""
                INSERT INTO tb_user_role (id, user_id, role_id, create_time) VALUES
                    (701, ?, 501, CURRENT_TIMESTAMP),
                    (702, ?, 501, CURRENT_TIMESTAMP)
                """, ALICE_ID, BOB_ID);
        jdbcTemplate.update("""
                INSERT INTO tb_role_permission (
                    id, role_id, permission_id, organization_id,
                    created_at, updated_at, deleted, creator_id, updater_id, version
                ) VALUES (
                    801, 501, 601, 0,
                    CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, false, 0, 0, 1
                )
                """);

        jdbcTemplate.update("""
                INSERT INTO tb_project (
                    id, name, code, description, status, owner_id, organization_id,
                    start_date, end_date, priority, progress, tags, color, type,
                    created_at, updated_at, deleted, creator_id, updater_id, version
                ) VALUES
                    (1001, ?, 'ORG-A-ONLY', 'Project that Alice should see', 1, ?, ?,
                     DATE '2026-01-01', DATE '2026-12-31', 2, 10, 'tenant,e2e', '#1677ff', 'SOFTWARE',
                     CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, false, ?, ?, 1),
                    (1002, ?, 'ORG-B-HIDDEN', 'Project that Alice must not see', 1, NULL, ?,
                     DATE '2026-01-01', DATE '2026-12-31', 2, 20, 'tenant,e2e', '#fa541c', 'SOFTWARE',
                     CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, false, ?, ?, 1)
                """, ORG_A_PROJECT, ALICE_ID, ORG_A, ALICE_ID, ALICE_ID,
                ORG_B_PROJECT, ORG_B, BOB_ID, BOB_ID);
    }

    @Test
    @DisplayName("组织A用户携带真实JWT访问项目列表时只能看到组织A项目")
    @SuppressWarnings("unchecked")
    void shouldHideOtherOrganizationProjects_whenListingProjectsWithJwtTenantContext() throws Exception {
        String token = loginAndExtractToken();

        assertThat(jwtTokenProvider.getOrganizationIdFromToken(token)).isEqualTo(ORG_A);

        MvcResult projectResult = mockMvc.perform(get("/api/v1/projects")
                        .header("Authorization", "Bearer " + token)
                        .param("page", "1")
                        .param("pageSize", "20"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andReturn();

        Map<String, Object> body = objectMapper.readValue(
                projectResult.getResponse().getContentAsString(),
                new TypeReference<>() {
                });
        Map<String, Object> data = (Map<String, Object>) body.get("data");
        List<Map<String, Object>> projects = (List<Map<String, Object>>) data.get("list");
        List<String> projectNames = projects.stream()
                .map(project -> (String) project.get("name"))
                .toList();

        assertThat(projectNames).contains(ORG_A_PROJECT);
        assertThat(projectNames).doesNotContain(ORG_B_PROJECT);
        assertThat(((Number) data.get("total")).longValue()).isEqualTo(1L);
    }

    @SuppressWarnings("unchecked")
    private String loginAndExtractToken() throws Exception {
        MvcResult loginResult = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "email": "alice@orga.test",
                                  "password": "TenantPass@123",
                                  "rememberMe": false
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.token").exists())
                .andReturn();

        Map<String, Object> body = objectMapper.readValue(
                loginResult.getResponse().getContentAsString(),
                new TypeReference<>() {
                });
        Map<String, Object> data = (Map<String, Object>) body.get("data");
        return (String) data.get("token");
    }

    private void resetSchema() {
        jdbcTemplate.execute("DROP TABLE IF EXISTS tb_project");
        jdbcTemplate.execute("DROP TABLE IF EXISTS tb_role_permission");
        jdbcTemplate.execute("DROP TABLE IF EXISTS tb_user_role");
        jdbcTemplate.execute("DROP TABLE IF EXISTS tb_permission");
        jdbcTemplate.execute("DROP TABLE IF EXISTS tb_role");
        jdbcTemplate.execute("DROP TABLE IF EXISTS tb_user");
        jdbcTemplate.execute("DROP TABLE IF EXISTS tb_audit_log");

        jdbcTemplate.execute("""
                CREATE TABLE tb_user (
                    id BIGINT PRIMARY KEY,
                    username VARCHAR(100) NOT NULL,
                    password VARCHAR(255) NOT NULL,
                    email VARCHAR(255),
                    phone VARCHAR(64),
                    avatar VARCHAR(500),
                    status INTEGER,
                    real_name VARCHAR(100),
                    department_id BIGINT,
                    organization_id BIGINT NOT NULL,
                    position VARCHAR(100),
                    preferences CLOB,
                    last_login_time TIMESTAMP,
                    last_login_ip VARCHAR(64),
                    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
                    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
                    create_time TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
                    update_time TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
                    deleted BOOLEAN DEFAULT FALSE,
                    deleted_by BIGINT,
                    creator_id BIGINT,
                    updater_id BIGINT,
                    version BIGINT DEFAULT 1
                )
                """);

        jdbcTemplate.execute("""
                CREATE TABLE tb_role (
                    id BIGINT PRIMARY KEY,
                    role_name VARCHAR(100) NOT NULL,
                    role_code VARCHAR(100) NOT NULL,
                    description VARCHAR(500),
                    sort INTEGER DEFAULT 0,
                    status INTEGER DEFAULT 0,
                    organization_id BIGINT NOT NULL,
                    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
                    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
                    create_time TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
                    update_time TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
                    deleted BOOLEAN DEFAULT FALSE,
                    deleted_by BIGINT,
                    creator_id BIGINT,
                    updater_id BIGINT,
                    version BIGINT DEFAULT 1
                )
                """);

        jdbcTemplate.execute("""
                CREATE TABLE tb_permission (
                    id BIGINT PRIMARY KEY,
                    permission_name VARCHAR(100) NOT NULL,
                    permission_code VARCHAR(100) NOT NULL,
                    type VARCHAR(50),
                    url VARCHAR(255),
                    path VARCHAR(255),
                    component VARCHAR(255),
                    method VARCHAR(20),
                    parent_id BIGINT DEFAULT 0,
                    sort INTEGER DEFAULT 0,
                    icon VARCHAR(100),
                    status INTEGER DEFAULT 0,
                    organization_id BIGINT NOT NULL,
                    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
                    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
                    create_time TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
                    update_time TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
                    deleted BOOLEAN DEFAULT FALSE,
                    deleted_by BIGINT,
                    creator_id BIGINT,
                    updater_id BIGINT,
                    version BIGINT DEFAULT 1
                )
                """);

        jdbcTemplate.execute("""
                CREATE TABLE tb_user_role (
                    id BIGINT PRIMARY KEY,
                    user_id BIGINT NOT NULL,
                    role_id BIGINT NOT NULL,
                    organization_id BIGINT NOT NULL DEFAULT 0,
                    create_time TIMESTAMP DEFAULT CURRENT_TIMESTAMP
                )
                """);

        jdbcTemplate.execute("""
                CREATE TABLE tb_role_permission (
                    id BIGINT PRIMARY KEY,
                    role_id BIGINT NOT NULL,
                    permission_id BIGINT NOT NULL,
                    organization_id BIGINT NOT NULL,
                    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
                    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
                    create_time TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
                    update_time TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
                    deleted BOOLEAN DEFAULT FALSE,
                    deleted_by BIGINT,
                    creator_id BIGINT,
                    updater_id BIGINT,
                    version BIGINT DEFAULT 1
                )
                """);

        jdbcTemplate.execute("""
                CREATE TABLE tb_project (
                    id BIGINT PRIMARY KEY,
                    name VARCHAR(255) NOT NULL,
                    code VARCHAR(100) NOT NULL,
                    description VARCHAR(1000),
                    status INTEGER,
                    owner_id BIGINT,
                    organization_id BIGINT NOT NULL,
                    start_date DATE,
                    end_date DATE,
                    priority INTEGER,
                    progress INTEGER,
                    tags VARCHAR(500),
                    cover_image VARCHAR(500),
                    icon VARCHAR(255),
                    color VARCHAR(32),
                    type VARCHAR(100),
                    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
                    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
                    create_time TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
                    update_time TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
                    deleted BOOLEAN DEFAULT FALSE,
                    deleted_by BIGINT,
                    creator_id BIGINT,
                    updater_id BIGINT,
                    version BIGINT DEFAULT 1
                )
                """);

        jdbcTemplate.execute("""
                CREATE TABLE tb_audit_log (
                    audit_id BIGINT GENERATED BY DEFAULT AS IDENTITY PRIMARY KEY,
                    organization_id BIGINT NOT NULL,
                    actor_id BIGINT,
                    actor_type VARCHAR(50),
                    action VARCHAR(100),
                    resource_type VARCHAR(100),
                    resource_id VARCHAR(100),
                    ip_address VARCHAR(64),
                    user_agent VARCHAR(500),
                    payload_hash VARCHAR(128),
                    before_payload CLOB,
                    after_payload CLOB,
                    result VARCHAR(50),
                    error_code VARCHAR(100),
                    occurred_at TIMESTAMP
                )
                """);
    }

    private void clearCaches() {
        for (String cacheName : cacheManager.getCacheNames()) {
            Cache cache = cacheManager.getCache(cacheName);
            if (cache != null) {
                cache.clear();
            }
        }
    }
}
