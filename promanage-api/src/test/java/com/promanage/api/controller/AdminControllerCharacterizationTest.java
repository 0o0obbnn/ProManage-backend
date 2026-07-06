package com.promanage.api.controller;

import com.promanage.ProManageApplication;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * AdminController characterization test — 捕获重构前响应.
 * <p>
 * 在后续「AdminController抽Service」重构前，固化以下行为，建立安全网：
 * <ul>
 *   <li>{@code GET /api/v1/admin/roles} 在已认证且具备 {@code permission:view}
 *       权限时返回 {@code 200} + Result 信封（{@code $.code}, {@code $.data}）</li>
 *   <li>未认证访问返回 {@code 401}</li>
 * </ul>
 *
 * <p>权限说明（SecurityConfig）：{@code /api/v1/admin/**} 端点要求
 * {@code ROLE_SUPER_ADMIN}，方法级 {@code @PreAuthorize("hasAuthority('permission:view')")}
 * 额外要求 {@code permission:view} 权限。
 *
 * @author ProManage Team
 */
@SpringBootTest(classes = ProManageApplication.class)
@AutoConfigureMockMvc
@ActiveProfiles("test")
@EnabledIfEnvironmentVariable(named = "PROMANAGE_INTEGRATION_TEST", matches = "true",
    disabledReason = "需要完整 H2 schema + RBAC seed 数据（与 AdminPermissionTest 同根因）。修复测试环境后移除此注解。")
@DisplayName("AdminController characterization test — 捕获重构前响应")
class AdminControllerCharacterizationTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    @WithMockUser(authorities = {"ROLE_SUPER_ADMIN", "permission:view"})
    @DisplayName("GET /api/v1/admin/roles 返回200 + Result信封")
    void getRoleListReturnsResultEnvelope() throws Exception {
        mockMvc.perform(get("/api/v1/admin/roles"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").exists())
                .andExpect(jsonPath("$.data").exists());
    }

    @Test
    @DisplayName("未登录访问 /api/v1/admin/roles 返回401")
    void unauthenticatedAccessReturns401() throws Exception {
        mockMvc.perform(get("/api/v1/admin/roles"))
                .andExpect(status().isUnauthorized());
    }
}
