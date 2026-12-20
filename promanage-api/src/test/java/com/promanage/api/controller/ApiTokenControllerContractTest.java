package com.promanage.api.controller;

import com.promanage.api.exception.GlobalExceptionHandler;
import com.promanage.infrastructure.security.SecurityUtils;
import com.promanage.service.IApiTokenService;
import com.promanage.service.dto.request.CreateApiTokenRequest;
import com.promanage.service.dto.response.ApiTokenCreatedResponse;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.List;
import java.util.Optional;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
@DisplayName("ApiTokenController 契约测试")
class ApiTokenControllerContractTest {

    private MockMvc mockMvc;

    @Mock
    private IApiTokenService apiTokenService;

    @InjectMocks
    private ApiTokenController apiTokenController;

    private MockedStatic<SecurityUtils> securityUtils;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(apiTokenController)
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
        securityUtils = mockStatic(SecurityUtils.class);
        securityUtils.when(SecurityUtils::getCurrentOrganizationId).thenReturn(Optional.of(1L));
        securityUtils.when(SecurityUtils::getCurrentUserId).thenReturn(Optional.of(9L));
    }

    @AfterEach
    void tearDown() {
        securityUtils.close();
    }

    @Test
    @DisplayName("GET /api/v1/open-platform/tokens 返回 Token 列表")
    void shouldListTokens() throws Exception {
        when(apiTokenService.listByOrganization(1L)).thenReturn(java.util.List.of());

        mockMvc.perform(get("/api/v1/open-platform/tokens"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data").isArray());
    }

    @Test
    @DisplayName("POST 签发 Token：明文仅在响应中出现一次")
    void shouldCreateTokenWithPlaintextOnce() throws Exception {
        when(apiTokenService.create(eq(1L), eq(9L), any(CreateApiTokenRequest.class)))
                .thenReturn(ApiTokenCreatedResponse.builder()
                        .id(3L)
                        .token("pmp_" + "a".repeat(32))
                        .tokenPrefix("pmp_" + "a".repeat(8))
                        .name("CI Token")
                        .build());

        mockMvc.perform(post("/api/v1/open-platform/tokens")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"CI Token\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.token").value("pmp_" + "a".repeat(32)))
                .andExpect(jsonPath("$.data.id").value(3));
    }

    @Test
    @DisplayName("POST revoke 吊销 Token")
    void shouldRevokeToken() throws Exception {
        mockMvc.perform(post("/api/v1/open-platform/tokens/3/revoke"))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("DELETE 删除 Token 返回成功")
    void shouldDeleteToken() throws Exception {
        mockMvc.perform(delete("/api/v1/open-platform/tokens/3"))
                .andExpect(status().isOk());
    }
}
