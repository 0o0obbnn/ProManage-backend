package com.promanage.api.controller;

import com.promanage.common.entity.User;
import com.promanage.api.exception.GlobalExceptionHandler;
import com.promanage.service.entity.Role;
import com.promanage.service.IAuthService;
import com.promanage.service.IPasswordService;
import com.promanage.service.IUserService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.nullable;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class AuthControllerContractTest {

    private MockMvc mockMvc;

    @Mock
    private IAuthService authService;

    @Mock
    private IUserService userService;

    @Mock
    private IPasswordService passwordService;

    @InjectMocks
    private AuthController authController;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(authController)
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    void shouldGetCurrentUser_whenGetAuthMe() throws Exception {
        User user = new User();
        user.setId(1L);
        user.setUsername("tester");
        user.setEmail("tester@example.com");
        user.setRealName("Tester");
        user.setDeleted(false);
        user.setStatus(1);

        when(userService.getByUsername("tester")).thenReturn(user);
        when(userService.getUserRoles(1L)).thenReturn(List.of());

        mockMvc.perform(get("/api/v1/auth/me")
                        .principal(new TestingAuthenticationToken("tester", null, "ROLE_USER")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.username").value("tester"));
    }

    @Test
    void shouldRefreshToken_whenValidRefreshTokenJson() throws Exception {
        User user = new User();
        user.setId(1L);
        user.setUsername("tester");
        user.setDeleted(false);
        user.setStatus(1);

        Role role = new Role();
        role.setRoleCode("USER");

        when(authService.isTokenBlacklisted(eq("refresh-token-123"))).thenReturn(false);
        when(authService.isTokenValid(eq("refresh-token-123"))).thenReturn(true);
        when(authService.extractUsername(eq("refresh-token-123"))).thenReturn("tester");
        when(userService.getByUsername("tester")).thenReturn(user);
        when(userService.getUserRoles(1L)).thenReturn(List.of(role));
        when(authService.generateAccessToken(eq("tester"), eq(1L), eq("ROLE_USER"), nullable(Long.class))).thenReturn("new-access-token");
        when(authService.getAccessTokenExpirationSeconds()).thenReturn(3600L);

        mockMvc.perform(post("/api/v1/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "refreshToken": "refresh-token-123"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.token").value("new-access-token"))
                .andExpect(jsonPath("$.data.refreshToken").value("refresh-token-123"));
    }

    @Test
    void shouldRejectRefreshToken_whenUserStatusDisabled() throws Exception {
        User user = new User();
        user.setId(2L);
        user.setUsername("disabled-user");
        user.setDeleted(false);
        user.setStatus(0);

        when(authService.isTokenBlacklisted(eq("refresh-token-disabled"))).thenReturn(false);
        when(authService.isTokenValid(eq("refresh-token-disabled"))).thenReturn(true);
        when(authService.extractUsername(eq("refresh-token-disabled"))).thenReturn("disabled-user");
        when(userService.getByUsername("disabled-user")).thenReturn(user);

        mockMvc.perform(post("/api/v1/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                .content("""
                                {
                                  "refreshToken": "refresh-token-disabled"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(401))
                .andExpect(jsonPath("$.message").value("账户已被禁用或锁定"));
    }

    @Test
    void shouldRejectRefreshToken_whenUserStatusLocked() throws Exception {
        User user = new User();
        user.setId(3L);
        user.setUsername("locked-user");
        user.setDeleted(false);
        user.setStatus(2);

        when(authService.isTokenBlacklisted(eq("refresh-token-locked"))).thenReturn(false);
        when(authService.isTokenValid(eq("refresh-token-locked"))).thenReturn(true);
        when(authService.extractUsername(eq("refresh-token-locked"))).thenReturn("locked-user");
        when(userService.getByUsername("locked-user")).thenReturn(user);

        mockMvc.perform(post("/api/v1/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                .content("""
                                {
                                  "refreshToken": "refresh-token-locked"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(401))
                .andExpect(jsonPath("$.message").value("账户已被禁用或锁定"));
    }
}
