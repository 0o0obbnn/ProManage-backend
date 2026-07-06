package com.promanage.api.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.promanage.api.support.MyBatisMapperScanTestConfig;
import com.promanage.infrastructure.security.JwtAuthenticationEntryPoint;
import com.promanage.infrastructure.security.JwtTokenProvider;
import com.promanage.infrastructure.security.SecurityConfig;
import com.promanage.infrastructure.security.TokenBlacklistService;
import com.promanage.service.ISecurityPolicyService;
import com.promanage.service.mapper.AuditLogMapper;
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

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 安全回归测试 - 安全策略端点权限码校验（M2-01b）
 * <p>
 * PolicyController 切换为专用权限码：
 *   GET /api/v1/admin/policies                 → policy:view
 *   POST /api/v1/admin/policies                → policy:manage
 *   PUT /api/v1/admin/policies/{id}            → policy:manage
 *   PUT /api/v1/admin/policies/{id}/status     → policy:manage
 * </p>
 * <p>
 * 本用例聚焦"越权 403"断言：持有 ROLE_ADMIN 但缺少对应权限码的请求必须返回 403。
 * </p>
 *
 * @author ProManage Team
 */
@WebMvcTest(
        value = PolicyController.class,
        excludeFilters = @Filter(type = FilterType.ASSIGNABLE_TYPE, classes = MapperFactoryBean.class),
        properties = "spring.main.lazy-initialization=true"
)
@Import({MyBatisMapperScanTestConfig.class, SecurityConfig.class, com.promanage.api.exception.GlobalExceptionHandler.class})
@DisplayName("安全策略端点权限码越权403回归测试")
class PolicyPermissionTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockitoBean
    private ISecurityPolicyService securityPolicyService;

    @MockitoBean
    private JwtTokenProvider jwtTokenProvider;

    @MockitoBean
    private TokenBlacklistService tokenBlacklistService;

    @MockitoBean
    private JwtAuthenticationEntryPoint jwtAuthenticationEntryPoint;

    @MockitoBean
    private RedisTemplate<String, String> redisTemplate;

    @MockitoBean
    private AuditLogMapper auditLogMapper;

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    // ==================== 缺少权限码 → 403 ====================

    @Test
    @DisplayName("缺少 policy:view 访问策略列表应返回403")
    void listPolicies_withoutPolicyView_shouldReturn403() throws Exception {
        mockMvc.perform(get("/api/v1/admin/policies")
                        .with(authentication(adminWithout("policy:view"))))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(403));
    }

    @Test
    @DisplayName("缺少 policy:manage 创建策略应返回403")
    void createPolicy_withoutPolicyManage_shouldReturn403() throws Exception {
        String body = """
                {"name": "test-policy", "scope": "GLOBAL", "riskLevel": "LOW"}
                """;
        mockMvc.perform(post("/api/v1/admin/policies")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body)
                        .with(authentication(adminWithout("policy:manage"))))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(403));
    }

    @Test
    @DisplayName("缺少 policy:manage 更新策略应返回403")
    void updatePolicy_withoutPolicyManage_shouldReturn403() throws Exception {
        String body = """
                {"name": "updated-policy", "scope": "GLOBAL", "riskLevel": "MEDIUM"}
                """;
        mockMvc.perform(put("/api/v1/admin/policies/{id}", 1L)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body)
                        .with(authentication(adminWithout("policy:manage"))))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(403));
    }

    @Test
    @DisplayName("缺少 policy:manage 更改策略状态应返回403")
    void updatePolicyStatus_withoutPolicyManage_shouldReturn403() throws Exception {
        String body = """
                {"enabled": false}
                """;
        mockMvc.perform(put("/api/v1/admin/policies/{id}/status", 1L)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body)
                        .with(authentication(adminWithout("policy:manage"))))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(403));
    }

    // ==================== 持有权限码 → 200（正向校验，证明授权码正确） ====================

    @Test
    @DisplayName("持有 policy:view 访问策略列表应返回200")
    void listPolicies_withPolicyView_shouldReturn200() throws Exception {
        mockMvc.perform(get("/api/v1/admin/policies")
                        .with(authentication(adminWith("policy:view"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200));
    }

    @Test
    @DisplayName("持有 policy:manage 创建策略应返回200")
    void createPolicy_withPolicyManage_shouldReturn200() throws Exception {
        String body = """
                {"name": "test-policy", "scope": "GLOBAL", "riskLevel": "LOW"}
                """;
        mockMvc.perform(post("/api/v1/admin/policies")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body)
                        .with(authentication(adminWith("policy:manage"))))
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
