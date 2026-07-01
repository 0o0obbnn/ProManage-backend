package com.promanage.api.controller;

import com.promanage.api.exception.GlobalExceptionHandler;
import com.promanage.common.entity.User;
import com.promanage.infrastructure.security.JwtTokenProvider;
import com.promanage.infrastructure.security.TokenBlacklistService;
import com.promanage.service.entity.Permission;
import com.promanage.service.entity.Role;
import com.promanage.service.IAuthService;
import com.promanage.service.IPasswordService;
import com.promanage.service.IUserService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.List;

import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.nullable;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * /auth/me 返回 authorities[]（扁平 resource:action 权限码集合）契约测试。
 * <p>
 * 对应任务 M2-04：验证 /me 与 /login 响应中的 authorities 仅为 resource:action 权限码，
 * 不含 ROLE_ 前缀或角色码；并验证不同角色用户返回不同权限集。
 * </p>
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("/auth/me authorities[] 权限码集合契约测试")
class AuthMeAuthoritiesTest {

    private MockMvc mockMvc;

    @Mock
    private IAuthService authService;

    @Mock
    private IUserService userService;

    @Mock
    private JwtTokenProvider jwtTokenProvider;

    @Mock
    private IPasswordService passwordService;

    @Mock
    private TokenBlacklistService tokenBlacklistService;

    @InjectMocks
    private AuthController authController;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(authController)
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    /**
     * 构建 resource:action 权限码的 Permission 实体。
     */
    private static Permission perm(String code) {
        Permission p = new Permission();
        p.setPermissionCode(code);
        return p;
    }

    @Test
    @DisplayName("/me 返回 authorities[] 为 resource:action 权限码集合，无 ROLE_ 前缀/无角色码")
    void meReturnsPermissionCodeAuthorities() throws Exception {
        User user = new User();
        user.setId(10L);
        user.setUsername("admin");
        user.setEmail("admin@example.com");
        user.setDeleted(false);
        user.setStatus(1);

        Role role = new Role();
        role.setRoleCode("SUPER_ADMIN");
        role.setRoleName("超级管理员");

        // 权限码为 resource:action 格式；混入重复码以验证去重
        when(userService.getByUsername("admin")).thenReturn(user);
        when(userService.getUserRoles(10L)).thenReturn(List.of(role));
        when(userService.getUserPermissions(10L)).thenReturn(List.of(
                perm("user:list"),
                perm("user:delete"),
                perm("project:update"),
                perm("user:delete") // 重复，应被去重
        ));

        mockMvc.perform(get("/api/v1/auth/me")
                        .principal(new TestingAuthenticationToken("admin", null, "ROLE_SUPER_ADMIN")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                // authorities 字段存在且为数组
                .andExpect(jsonPath("$.data.authorities").isArray())
                // 含有 resource:action 权限码
                .andExpect(jsonPath("$.data.authorities[?(@=='user:list')]").exists())
                .andExpect(jsonPath("$.data.authorities[?(@=='user:delete')]").exists())
                .andExpect(jsonPath("$.data.authorities[?(@=='project:update')]").exists())
                // 严禁出现 ROLE_ 前缀条目
                .andExpect(jsonPath("$.data.authorities[?(@ =~ /^ROLE_.*$/)]").doesNotExist())
                // 严禁角色码（SUPER_ADMIN）泄漏到 authorities
                .andExpect(jsonPath("$.data.authorities[?(@=='SUPER_ADMIN')]").doesNotExist());
    }

    @Test
    @DisplayName("不同角色用户 /me 返回不同 authorities 集合")
    void differentRolesReturnDifferentAuthorities() throws Exception {
        // ---- 用户 A：SUPER_ADMIN，拥有 user:delete ----
        User admin = new User();
        admin.setId(20L);
        admin.setUsername("admin");
        admin.setEmail("admin@example.com");
        admin.setDeleted(false);
        admin.setStatus(1);
        Role adminRole = new Role();
        adminRole.setRoleCode("SUPER_ADMIN");

        when(userService.getByUsername("admin")).thenReturn(admin);
        when(userService.getUserRoles(20L)).thenReturn(List.of(adminRole));
        when(userService.getUserPermissions(20L)).thenReturn(List.of(
                perm("user:list"), perm("user:delete"), perm("project:create")
        ));

        // ---- 用户 B：PROJECT_MEMBER，无 user:delete ----
        User member = new User();
        member.setId(21L);
        member.setUsername("member");
        member.setEmail("member@example.com");
        member.setDeleted(false);
        member.setStatus(1);
        Role memberRole = new Role();
        memberRole.setRoleCode("PROJECT_MEMBER");

        when(userService.getByUsername("member")).thenReturn(member);
        when(userService.getUserRoles(21L)).thenReturn(List.of(memberRole));
        when(userService.getUserPermissions(21L)).thenReturn(List.of(
                perm("project:view"), perm("task:update")
        ));

        // 管理员拥有 user:delete
        mockMvc.perform(get("/api/v1/auth/me")
                        .principal(new TestingAuthenticationToken("admin", null, "ROLE_SUPER_ADMIN")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.authorities[?(@=='user:delete')]").exists());

        // 普通成员不拥有 user:delete，但拥有 task:update
        mockMvc.perform(get("/api/v1/auth/me")
                        .principal(new TestingAuthenticationToken("member", null, "ROLE_PROJECT_MEMBER")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.authorities[?(@=='user:delete')]").doesNotExist())
                .andExpect(jsonPath("$.data.authorities[?(@=='task:update')]").exists());
    }

    @Test
    @DisplayName("/login 响应 userInfo 同样携带 authorities 权限码集合")
    void loginReturnsAuthoritiesInUserInfo() throws Exception {
        User user = new User();
        user.setId(30L);
        user.setUsername("tester");
        user.setEmail("tester@example.com");
        user.setStatus(1);
        user.setDeleted(false);

        Role role = new Role();
        role.setRoleCode("USER");

        when(authService.authenticate("tester@example.com", "Test@123456")).thenReturn(user);
        when(userService.getUserRoles(30L)).thenReturn(List.of(role));
        when(userService.getUserPermissions(30L)).thenReturn(List.of(
                perm("user:list"), perm("user:list") // 重复以验证去重
        ));
        when(jwtTokenProvider.generateToken(eq("tester"), eq(30L), eq("ROLE_USER"), nullable(Long.class)))
                .thenReturn("access-token");
        when(jwtTokenProvider.getJwtExpirationMs()).thenReturn(3600000L);

        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "email": "tester@example.com",
                                  "password": "Test@123456",
                                  "rememberMe": false
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.userInfo.authorities").isArray())
                .andExpect(jsonPath("$.data.userInfo.authorities[?(@=='user:list')]").exists())
                // 无 ROLE_ 前缀、无角色码
                .andExpect(jsonPath("$.data.userInfo.authorities[?(@ =~ /^ROLE_.*$/)]").doesNotExist())
                .andExpect(jsonPath("$.data.userInfo.authorities[?(@=='USER')]").doesNotExist());
    }
}
