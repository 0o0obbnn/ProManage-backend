package com.promanage.api.controller;

import com.promanage.api.exception.GlobalExceptionHandler;
import com.promanage.common.entity.User;
import com.promanage.infrastructure.security.JwtTokenProvider;
import com.promanage.infrastructure.security.TokenBlacklistService;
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

@ExtendWith(MockitoExtension.class)
@DisplayName("AuthController standalone contract tests")
class AuthControllerTest {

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

    @Test
    @DisplayName("login returns access token and user info for valid credentials")
    void shouldLoginSuccessfully_whenValidCredentials() throws Exception {
        User user = new User();
        user.setId(1L);
        user.setUsername("tester");
        user.setEmail("tester@example.com");
        user.setPhone("13800138000");
        user.setStatus(1);
        user.setDeleted(false);

        Role role = new Role();
        role.setRoleCode("USER");

        when(authService.authenticate("tester@example.com", "Test@123456")).thenReturn(user);
        when(userService.getUserRoles(1L)).thenReturn(List.of(role));
        when(jwtTokenProvider.generateToken(eq("tester"), eq(1L), eq("ROLE_USER"), nullable(Long.class))).thenReturn("access-token");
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
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.token").value("access-token"))
                .andExpect(jsonPath("$.data.tokenType").value("Bearer"))
                .andExpect(jsonPath("$.data.userInfo.username").value("tester"))
                .andExpect(jsonPath("$.data.userInfo.email").value("t***@e***.com"))
                .andExpect(jsonPath("$.data.userInfo.phone").value("138****8000"));
    }

    @Test
    @DisplayName("refresh returns business error code when user status is disabled")
    void shouldRejectRefresh_whenStatusIsDisabled() throws Exception {
        User user = new User();
        user.setId(1L);
        user.setUsername("tester");
        user.setDeleted(false);
        user.setStatus(0);

        when(tokenBlacklistService.isBlacklisted("refresh-token")).thenReturn(false);
        when(jwtTokenProvider.validateToken("refresh-token")).thenReturn(true);
        when(jwtTokenProvider.getUsernameFromToken("refresh-token")).thenReturn("tester");
        when(userService.getByUsername("tester")).thenReturn(user);

        mockMvc.perform(post("/api/v1/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "refreshToken": "refresh-token"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(401))
                .andExpect(jsonPath("$.message").value("账户已被禁用或锁定"));
    }

    @Test
    @DisplayName("me endpoint uses GET and returns current user info")
    void shouldGetCurrentUser_whenGetAuthMe() throws Exception {
        User user = new User();
        user.setId(2L);
        user.setUsername("reader");
        user.setEmail("reader@example.com");
        user.setDeleted(false);
        user.setStatus(1);

        when(userService.getByUsername("reader")).thenReturn(user);
        when(userService.getUserRoles(2L)).thenReturn(List.of());

        mockMvc.perform(get("/api/v1/auth/me")
                        .principal(new TestingAuthenticationToken("reader", null, "ROLE_USER")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.username").value("reader"));
    }
}
