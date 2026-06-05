package com.promanage.api.controller;

import com.promanage.api.exception.GlobalExceptionHandler;
import com.promanage.infrastructure.security.SecurityUtils;
import com.promanage.service.IDashboardService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.Map;
import java.util.Optional;

import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class DashboardControllerTest {

    private MockMvc mockMvc;

    @Mock
    private IDashboardService dashboardService;

    @InjectMocks
    private DashboardController dashboardController;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(dashboardController)
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    @DisplayName("should return dev task flow")
    void shouldReturnDevTaskFlow() throws Exception {
        try (MockedStatic<SecurityUtils> securityUtils = mockStatic(SecurityUtils.class)) {
            securityUtils.when(SecurityUtils::getCurrentUserId).thenReturn(Optional.of(1L));
            when(dashboardService.getDevTaskFlow(eq(1L))).thenReturn(Map.of("myTasks", java.util.List.of()));

            mockMvc.perform(get("/api/v1/dashboard/dev/task-flow"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value(200));
        }
    }

    @Test
    @DisplayName("should return pm feedback aggregate")
    void shouldReturnPmFeedbackAggregate() throws Exception {
        try (MockedStatic<SecurityUtils> securityUtils = mockStatic(SecurityUtils.class)) {
            securityUtils.when(SecurityUtils::getCurrentUserId).thenReturn(Optional.of(1L));
            when(dashboardService.getPmFeedbackAggregate(eq(1L))).thenReturn(Map.of("urgentTopics", java.util.List.of()));

            mockMvc.perform(get("/api/v1/dashboard/pm/feedback-aggregate"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value(200));
        }
    }

    @Test
    @DisplayName("should return exec portfolio")
    void shouldReturnExecPortfolio() throws Exception {
        try (MockedStatic<SecurityUtils> securityUtils = mockStatic(SecurityUtils.class)) {
            securityUtils.when(SecurityUtils::getCurrentUserId).thenReturn(Optional.of(1L));
            when(dashboardService.getExecPortfolio(eq(1L))).thenReturn(Map.of("pulse", Map.of()));

            mockMvc.perform(get("/api/v1/dashboard/exec/portfolio"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value(200));
        }
    }

    @Test
    @DisplayName("should return qa lab")
    void shouldReturnQaLab() throws Exception {
        try (MockedStatic<SecurityUtils> securityUtils = mockStatic(SecurityUtils.class)) {
            securityUtils.when(SecurityUtils::getCurrentUserId).thenReturn(Optional.of(1L));
            when(dashboardService.getQaLab(eq(1L))).thenReturn(Map.of("testMatrix", java.util.List.of()));

            mockMvc.perform(get("/api/v1/dashboard/qa/lab"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value(200));
        }
    }

    @Test
    @DisplayName("should return auditor timeline")
    void shouldReturnAuditorTimeline() throws Exception {
        try (MockedStatic<SecurityUtils> securityUtils = mockStatic(SecurityUtils.class)) {
            securityUtils.when(SecurityUtils::getCurrentUserId).thenReturn(Optional.of(1L));
            when(dashboardService.getAuditorTimeline(eq(1L))).thenReturn(Map.of("changes", java.util.List.of()));

            mockMvc.perform(get("/api/v1/dashboard/ext-auditor/timeline"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value(200));
        }
    }

    @Test
    @DisplayName("should return 501 for vendor scope")
    void shouldReturnNotImplementedForVendorScope() throws Exception {
        try (MockedStatic<SecurityUtils> securityUtils = mockStatic(SecurityUtils.class)) {
            securityUtils.when(SecurityUtils::getCurrentUserId).thenReturn(Optional.of(1L));

            mockMvc.perform(get("/api/v1/dashboard/ext-vendor/scope"))
                    .andExpect(status().isNotImplemented())
                    .andExpect(jsonPath("$.code").value(501));
        }
    }

    @Test
    @DisplayName("should return 401 when unauthenticated")
    void shouldReturnUnauthorizedWhenNotAuthenticated() throws Exception {
        try (MockedStatic<SecurityUtils> securityUtils = mockStatic(SecurityUtils.class)) {
            securityUtils.when(SecurityUtils::getCurrentUserId).thenReturn(Optional.empty());

            mockMvc.perform(get("/api/v1/dashboard/dev/task-flow"))
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.code").value(401));
        }
    }
}
