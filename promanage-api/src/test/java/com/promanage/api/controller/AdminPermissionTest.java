package com.promanage.api.controller;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.promanage.api.support.MyBatisMapperScanTestConfig;
import com.promanage.infrastructure.security.JwtAuthenticationEntryPoint;
import com.promanage.infrastructure.security.JwtTokenProvider;
import com.promanage.infrastructure.security.SecurityConfig;
import com.promanage.infrastructure.security.TokenBlacklistService;
import com.promanage.service.IAuditLogService;
import com.promanage.service.IPermissionService;
import com.promanage.service.IRoleService;
import com.promanage.service.IUserService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.ComponentScan.Filter;
import org.springframework.context.annotation.FilterType;
import org.springframework.context.annotation.Import;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.mybatis.spring.mapper.MapperFactoryBean;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 安全回归测试 - 管理员视图端点权限码校验（M2-01b）
 * <p>
 * AdminController（角色/审计日志端点）改为基于权限码授权：
 *   /roles GET、/roles/{id}/permissions GET  → permission:view
 *   /roles/{id}/permissions PUT              → permission:assign
 *   /audit-logs GET、/audit-logs/{id} GET     → audit:view
 * </p>
 * <p>
 * 本用例聚焦"越权 403"断言：持有 ROLE_ADMIN（通过 /api/v1/admin/** 的 URL 级 hasRole("ADMIN")）
 * 但缺少对应权限码的请求，必须在方法级被拒绝并返回 403。
 * </p>
 *
 * @author ProManage Team
 */
@WebMvcTest(
        value = AdminController.class,
        excludeFilters = @Filter(type = FilterType.ASSIGNABLE_TYPE, classes = MapperFactoryBean.class),
        properties = "spring.main.lazy-initialization=true"
)
@Import({MyBatisMapperScanTestConfig.class, SecurityConfig.class, com.promanage.api.exception.GlobalExceptionHandler.class})
@DisplayName("管理员端点权限码越权403回归测试")
class AdminPermissionTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockitoBean
    private IRoleService roleService;

    @MockitoBean
    private IPermissionService permissionService;

    @MockitoBean
    private IAuditLogService auditLogService;

    @MockitoBean
    private IUserService userService;

    @MockitoBean
    private JwtTokenProvider jwtTokenProvider;

    @MockitoBean
    private TokenBlacklistService tokenBlacklistService;

    @MockitoBean
    private JwtAuthenticationEntryPoint jwtAuthenticationEntryPoint;

    @MockitoBean
    private RedisTemplate<String, String> redisTemplate;

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    // ==================== 缺少权限码 → 403 ====================

    @Test
    @DisplayName("缺少 permission:view 访问角色列表应返回403")
    void listRoles_withoutPermissionView_shouldReturn403() throws Exception {
        mockMvc.perform(get("/api/v1/admin/roles")
                        .with(authentication(adminWithout("permission:view"))))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(403));
    }

    @Test
    @DisplayName("缺少 permission:view 访问角色权限树应返回403")
    void getRolePermissions_withoutPermissionView_shouldReturn403() throws Exception {
        mockMvc.perform(get("/api/v1/admin/roles/{roleId}/permissions", 1L)
                        .with(authentication(adminWithout("permission:view"))))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(403));
    }

    @Test
    @DisplayName("缺少 permission:assign 更新角色权限应返回403")
    void updateRolePermissions_withoutPermissionAssign_shouldReturn403() throws Exception {
        Map<String, Object> payload = Map.of("permissionCodes", List.of("user:view"));
        mockMvc.perform(put("/api/v1/admin/roles/{roleId}/permissions", 1L)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(payload))
                        .with(authentication(adminWithout("permission:assign"))))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(403));
    }

    @Test
    @DisplayName("缺少 audit:view 访问审计日志列表应返回403")
    void listAuditLogs_withoutAuditView_shouldReturn403() throws Exception {
        mockMvc.perform(get("/api/v1/admin/audit-logs")
                        .param("page", "1")
                        .param("pageSize", "20")
                        .with(authentication(adminWithout("audit:view"))))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(403));
    }

    @Test
    @DisplayName("缺少 audit:view 访问审计日志详情应返回403")
    void getAuditLogDetail_withoutAuditView_shouldReturn403() throws Exception {
        mockMvc.perform(get("/api/v1/admin/audit-logs/{logId}", 1L)
                        .with(authentication(adminWithout("audit:view"))))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(403));
    }

    // ==================== 持有权限码 → 200（正向校验，证明端点可达且授权码正确） ====================

    @Test
    @DisplayName("持有 permission:view 访问角色列表应返回200")
    void listRoles_withPermissionView_shouldReturn200() throws Exception {
        mockMvc.perform(get("/api/v1/admin/roles")
                        .with(authentication(adminWith("permission:view"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200));
    }

    @Test
    @DisplayName("持有 audit:view 访问审计日志列表应返回200")
    void listAuditLogs_withAuditView_shouldReturn200() throws Exception {
        when(auditLogService.queryAuditLogs(any(), any())).thenReturn(new Page<>());

        mockMvc.perform(get("/api/v1/admin/audit-logs")
                        .param("page", "1")
                        .param("pageSize", "20")
                        .with(authentication(adminWith("audit:view"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200));
    }

    /**
     * 构造一个持有 ROLE_SUPER_ADMIN（通过 /api/v1/admin/** URL 级 hasRole("SUPER_ADMIN") 校验）
     * 但缺少指定权限码的认证主体，用于验证方法级 @PreAuthorize 拒绝。
     */
    private Authentication adminWithout(String missingCode) {
        List<GrantedAuthority> authorities = new ArrayList<>();
        authorities.add(new SimpleGrantedAuthority("ROLE_SUPER_ADMIN"));
        // 故意不带 missingCode
        return buildAuth(authorities);
    }

    /**
     * 构造一个持有 ROLE_SUPER_ADMIN + 指定权限码的认证主体，用于正向 200 校验。
     */
    private Authentication adminWith(String code) {
        List<GrantedAuthority> authorities = new ArrayList<>();
        authorities.add(new SimpleGrantedAuthority("ROLE_SUPER_ADMIN"));
        authorities.add(new SimpleGrantedAuthority(code));
        return buildAuth(authorities);
    }

    private Authentication buildAuth(List<GrantedAuthority> authorities) {
        UsernamePasswordAuthenticationToken token =
                new UsernamePasswordAuthenticationToken("mockAdmin", "password", authorities);
        Map<String, Object> details = new HashMap<>();
        details.put("userId", 1L);
        token.setDetails(details);
        return token;
    }
}
