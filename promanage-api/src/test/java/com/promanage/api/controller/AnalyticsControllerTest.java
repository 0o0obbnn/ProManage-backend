package com.promanage.api.controller;

import com.promanage.api.exception.GlobalExceptionHandler;
import com.promanage.common.domain.ResultCode;
import com.promanage.common.entity.User;
import com.promanage.infrastructure.security.SecurityUtils;
import com.promanage.service.IAnalyticsService;
import com.promanage.service.IUserService;
import com.promanage.service.impl.ActiveMetricsScheduler;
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

import java.util.Collections;
import java.util.Map;
import java.util.Optional;

import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
@DisplayName("AnalyticsController 单元测试")
class AnalyticsControllerTest {

    @Mock
    private IAnalyticsService analyticsService;

    @Mock
    private ActiveMetricsScheduler activeMetricsScheduler;

    @Mock
    private IUserService userService;

    @InjectMocks
    private AnalyticsController analyticsController;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(analyticsController)
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @AfterEach
    void tearDown() {
        // Clear security context after each test
    }

    @Test
    @DisplayName("getActiveMetrics - 动态获取当前用户的 organizationId")
    void getActiveMetrics_shouldUseUserOrganizationId() throws Exception {
        Long userId = 99L;
        Long organizationId = 5L;

        User mockUser = new User();
        mockUser.setId(userId);
        mockUser.setOrganizationId(organizationId);

        when(userService.getById(userId)).thenReturn(mockUser);
        when(activeMetricsScheduler.getMetricsForOrg(organizationId)).thenReturn(Map.of("WAU", 42, "WAT", 12));

        try (MockedStatic<SecurityUtils> securityUtils = mockStatic(SecurityUtils.class)) {
            securityUtils.when(SecurityUtils::getCurrentUserId).thenReturn(Optional.of(userId));

            mockMvc.perform(get("/api/v1/analytics/active-metrics")
                            .contentType(MediaType.APPLICATION_JSON))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value(200))
                    .andExpect(jsonPath("$.data.WAU").value(42))
                    .andExpect(jsonPath("$.data.WAT").value(12));
        }

        verify(userService).getById(userId);
        verify(activeMetricsScheduler).getMetricsForOrg(organizationId);
    }

    @Test
    @DisplayName("getActiveMetrics - 当用户没有关联组织时默认使用 1L")
    void getActiveMetrics_shouldFallbackToDefaultOrg_whenUserHasNoOrg() throws Exception {
        Long userId = 99L;

        User mockUser = new User();
        mockUser.setId(userId);
        mockUser.setOrganizationId(null); // No organization

        when(userService.getById(userId)).thenReturn(mockUser);
        when(activeMetricsScheduler.getMetricsForOrg(1L)).thenReturn(Map.of("WAU", 10, "WAT", 3));

        try (MockedStatic<SecurityUtils> securityUtils = mockStatic(SecurityUtils.class)) {
            securityUtils.when(SecurityUtils::getCurrentUserId).thenReturn(Optional.of(userId));

            mockMvc.perform(get("/api/v1/analytics/active-metrics")
                            .contentType(MediaType.APPLICATION_JSON))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value(200))
                    .andExpect(jsonPath("$.data.WAU").value(10))
                    .andExpect(jsonPath("$.data.WAT").value(3));
        }

        verify(userService).getById(userId);
        verify(activeMetricsScheduler).getMetricsForOrg(1L);
    }

    @Test
    @DisplayName("getActiveMetrics - 未登录用户访问时抛出 UNAUTHORIZED")
    void getActiveMetrics_shouldThrowUnauthorized_whenNotLoggedIn() throws Exception {
        try (MockedStatic<SecurityUtils> securityUtils = mockStatic(SecurityUtils.class)) {
            securityUtils.when(SecurityUtils::getCurrentUserId).thenReturn(Optional.empty());

            mockMvc.perform(get("/api/v1/analytics/active-metrics")
                            .contentType(MediaType.APPLICATION_JSON))
                    .andExpect(status().isOk()) // Global exception handler wraps BusinessException, returning 200 wrapper with error code
                    .andExpect(jsonPath("$.code").value(ResultCode.UNAUTHORIZED.getCode()));
        }

        verifyNoInteractions(userService);
        verifyNoInteractions(activeMetricsScheduler);
    }
}
