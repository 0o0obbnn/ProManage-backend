package com.promanage.api.controller;

import com.promanage.api.exception.GlobalExceptionHandler;
import com.promanage.service.service.IAnalyticsService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.LinkedHashMap;
import java.util.Map;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
@DisplayName("AnalyticsController - contract tests")
class AnalyticsControllerContractTest {

    private MockMvc mockMvc;

    @Mock
    private IAnalyticsService analyticsService;

    @InjectMocks
    private AnalyticsController analyticsController;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(analyticsController)
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Nested
    @DisplayName("GET /api/v1/analytics/dashboard")
    class Dashboard {

        @Test
        @DisplayName("should return enriched dashboard stats with contract keys")
        void shouldReturnDashboardStats_whenCalled() throws Exception {
            Map<String, Object> stats = Map.of(
                    "total_documents", 5L,
                    "total_tasks", 8L,
                    "total_test_cases", 3L,
                    "open_tasks", 6L,
                    "done_tasks", 2L
            );
            when(analyticsService.getDashboardStats(10L)).thenReturn(stats);

            mockMvc.perform(get("/api/v1/analytics/dashboard").param("projectId", "10"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value(200))
                    .andExpect(jsonPath("$.data.total_documents").value(5))
                    .andExpect(jsonPath("$.data.total_tasks").value(8))
                    .andExpect(jsonPath("$.data.total_test_cases").value(3))
                    .andExpect(jsonPath("$.data.open_tasks").value(6))
                    .andExpect(jsonPath("$.data.done_tasks").value(2));
        }
    }

    @Nested
    @DisplayName("GET /api/v1/analytics/documents")
    class Documents {

        @Test
        @DisplayName("should return document stats with total, by_status, by_type")
        void shouldReturnDocumentStats_whenCalled() throws Exception {
            Map<String, Object> byStatus = Map.of("draft", 2L, "published", 3L, "review", 1L, "archived", 0L);
            Map<String, Object> byType = Map.of("prd", 2L, "api", 1L, "design", 1L, "test", 1L, "other", 1L);
            Map<String, Object> stats = new LinkedHashMap<>();
            stats.put("total", 6L);
            stats.put("by_status", byStatus);
            stats.put("by_type", byType);

            when(analyticsService.getDocumentStats(10L)).thenReturn(stats);

            mockMvc.perform(get("/api/v1/analytics/documents").param("projectId", "10"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.data.total").value(6))
                    .andExpect(jsonPath("$.data.by_status.draft").value(2))
                    .andExpect(jsonPath("$.data.by_status.published").value(3))
                    .andExpect(jsonPath("$.data.by_type.prd").value(2));
        }
    }

    @Nested
    @DisplayName("GET /api/v1/analytics/tasks")
    class Tasks {

        @Test
        @DisplayName("should return task stats with total, open, done, by_status")
        void shouldReturnTaskStats_whenCalled() throws Exception {
            Map<String, Object> byStatus = Map.of("todo", 3L, "in_progress", 2L, "done", 4L,
                    "review", 1L, "cancelled", 0L, "blocked", 0L);
            Map<String, Object> stats = new LinkedHashMap<>();
            stats.put("total", 10L);
            stats.put("open", 6L);
            stats.put("done", 4L);
            stats.put("by_status", byStatus);

            when(analyticsService.getTaskStats(10L)).thenReturn(stats);

            mockMvc.perform(get("/api/v1/analytics/tasks").param("projectId", "10"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.data.total").value(10))
                    .andExpect(jsonPath("$.data.open").value(6))
                    .andExpect(jsonPath("$.data.done").value(4))
                    .andExpect(jsonPath("$.data.by_status.todo").value(3));
        }
    }

    @Nested
    @DisplayName("GET /api/v1/analytics/test-cases/reusability")
    class TestCaseReusability {

        @Test
        @DisplayName("should return reusability stats with total and reusable_rate")
        void shouldReturnTestCaseReusability_whenCalled() throws Exception {
            Map<String, Object> stats = Map.of("total", 10L, "reusable_rate", 0.7);
            when(analyticsService.getTestCaseReusability(10L)).thenReturn(stats);

            mockMvc.perform(get("/api/v1/analytics/test-cases/reusability").param("projectId", "10"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.data.total").value(10))
                    .andExpect(jsonPath("$.data.reusable_rate").value(0.7));
        }
    }
}
