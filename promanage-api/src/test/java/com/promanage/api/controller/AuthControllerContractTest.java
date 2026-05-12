package com.promanage.api.controller;

import com.promanage.common.entity.User;
import com.promanage.api.exception.GlobalExceptionHandler;
import com.promanage.infrastructure.security.JwtTokenProvider;
import com.promanage.infrastructure.security.TokenBlacklistService;
import com.promanage.service.entity.Role;
import com.promanage.service.service.IAuthService;
import com.promanage.service.service.IPasswordService;
import com.promanage.service.service.IUserService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.test.context.junit.jupiter.SpringExtension;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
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
    void shouldGetCurrentUser_whenPostAuthMe() throws Exception {
        User user = new User();
        user.setId(1L);
        user.setUsername("tester");
        user.setEmail("tester@example.com");
        user.setRealName("Tester");
        user.setDeleted(false);

        when(userService.getByUsername("tester")).thenReturn(user);
        when(userService.getUserRoles(1L)).thenReturn(List.of());

        mockMvc.perform(post("/api/v1/auth/me")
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

        Role role = new Role();
        role.setRoleCode("USER");

        when(tokenBlacklistService.isBlacklisted(eq("refresh-token-123"))).thenReturn(false);
        when(jwtTokenProvider.validateToken(eq("refresh-token-123"))).thenReturn(true);
        when(jwtTokenProvider.getUsernameFromToken(eq("refresh-token-123"))).thenReturn("tester");
        when(userService.getByUsername("tester")).thenReturn(user);
        when(userService.getUserRoles(1L)).thenReturn(List.of(role));
        when(jwtTokenProvider.generateToken(eq("tester"), eq(1L), eq("ROLE_USER"))).thenReturn("new-access-token");
        when(jwtTokenProvider.getJwtExpirationMs()).thenReturn(3600000L);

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
}
