package com.promanage.service.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.promanage.service.mapper.DocumentMapper;
import com.promanage.service.mapper.TaskMapper;
import com.promanage.service.mapper.TestCaseMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("AnalyticsServiceImpl - metric aggregation tests")
class AnalyticsServiceImplTest {

    @Mock
    private DocumentMapper documentMapper;

    @Mock
    private TaskMapper taskMapper;

    @Mock
    private TestCaseMapper testCaseMapper;

    @InjectMocks
    private AnalyticsServiceImpl analyticsService;

    private static final Long PROJECT_ID = 10L;

    @Nested
    @DisplayName("getDashboardStats")
    class GetDashboardStats {

        @Test
        @DisplayName("should return enriched dashboard with open_tasks, done_tasks, total_documents, total_tasks, total_test_cases")
        void shouldReturnEnrichedDashboard_whenProjectIdProvided() {
            // Arrange: total counts
            when(documentMapper.selectCount(any(LambdaQueryWrapper.class))).thenReturn(5L);
            when(testCaseMapper.selectCount(any(LambdaQueryWrapper.class))).thenReturn(3L);
            // Task counts: first call = total (8), second call = done (2)
            // But we cannot guarantee order; we use sequential returns
            when(taskMapper.selectCount(any(LambdaQueryWrapper.class)))
                    .thenReturn(8L)   // total tasks
                    .thenReturn(2L);  // done tasks (status = 3)

            // Act
            Map<String, Object> stats = analyticsService.getDashboardStats(PROJECT_ID);

            // Assert: all contract keys present
            assertThat(stats).containsKey("total_documents");
            assertThat(stats).containsKey("total_tasks");
            assertThat(stats).containsKey("total_test_cases");
            assertThat(stats).containsKey("open_tasks");
            assertThat(stats).containsKey("done_tasks");

            assertThat(stats.get("total_documents")).isEqualTo(5L);
            assertThat(stats.get("total_tasks")).isEqualTo(8L);
            assertThat(stats.get("total_test_cases")).isEqualTo(3L);
            assertThat(stats.get("done_tasks")).isEqualTo(2L);
            assertThat(stats.get("open_tasks")).isEqualTo(6L); // 8 - 2
        }

        @Test
        @DisplayName("should return zeroes when no data exists")
        void shouldReturnZeroes_whenNoData() {
            when(documentMapper.selectCount(any(LambdaQueryWrapper.class))).thenReturn(0L);
            when(taskMapper.selectCount(any(LambdaQueryWrapper.class))).thenReturn(0L);
            when(testCaseMapper.selectCount(any(LambdaQueryWrapper.class))).thenReturn(0L);

            Map<String, Object> stats = analyticsService.getDashboardStats(PROJECT_ID);

            assertThat(stats.get("total_documents")).isEqualTo(0L);
            assertThat(stats.get("total_tasks")).isEqualTo(0L);
            assertThat(stats.get("total_test_cases")).isEqualTo(0L);
            assertThat(stats.get("open_tasks")).isEqualTo(0L);
            assertThat(stats.get("done_tasks")).isEqualTo(0L);
        }

        @Test
        @DisplayName("should work with null projectId (global stats)")
        void shouldWorkWithNullProjectId() {
            when(documentMapper.selectCount(any(LambdaQueryWrapper.class))).thenReturn(20L);
            when(taskMapper.selectCount(any(LambdaQueryWrapper.class)))
                    .thenReturn(50L)
                    .thenReturn(15L);
            when(testCaseMapper.selectCount(any(LambdaQueryWrapper.class))).thenReturn(10L);

            Map<String, Object> stats = analyticsService.getDashboardStats(null);

            assertThat(stats.get("total_documents")).isEqualTo(20L);
            assertThat(stats.get("total_tasks")).isEqualTo(50L);
            assertThat(stats.get("total_test_cases")).isEqualTo(10L);
            assertThat(stats.get("done_tasks")).isEqualTo(15L);
            assertThat(stats.get("open_tasks")).isEqualTo(35L);
        }
    }

    @Nested
    @DisplayName("getDocumentStats")
    class GetDocumentStats {

        @Test
        @DisplayName("should return total, by_status, and by_type breakdowns")
        void shouldReturnDetailedDocumentStats() {
            // Total documents
            when(documentMapper.selectCount(any(LambdaQueryWrapper.class))).thenReturn(10L);

            Map<String, Object> stats = analyticsService.getDocumentStats(PROJECT_ID);

            assertThat(stats).containsKey("total");
            assertThat(stats).containsKey("by_status");
            assertThat(stats).containsKey("by_type");
            assertThat(stats.get("total")).isEqualTo(10L);

            // Verify by_status map contains all expected status keys with correct types
            @SuppressWarnings("unchecked")
            Map<String, Object> byStatus = (Map<String, Object>) stats.get("by_status");
            assertThat(byStatus).containsKeys("draft", "review", "published", "archived");
            assertThat(byStatus.values()).allMatch(v -> v instanceof Long);

            // Verify by_type map contains all expected type keys with correct types
            @SuppressWarnings("unchecked")
            Map<String, Object> byType = (Map<String, Object>) stats.get("by_type");
            assertThat(byType).containsKeys("prd", "design", "api", "test", "other");
            assertThat(byType.values()).allMatch(v -> v instanceof Long);
        }

        @Test
        @DisplayName("should return zeroes when no documents")
        void shouldReturnZeroes_whenNoDocuments() {
            when(documentMapper.selectCount(any(LambdaQueryWrapper.class))).thenReturn(0L);

            Map<String, Object> stats = analyticsService.getDocumentStats(PROJECT_ID);

            assertThat(stats.get("total")).isEqualTo(0L);
        }
    }

    @Nested
    @DisplayName("getTaskStats")
    class GetTaskStats {

        @Test
        @DisplayName("should return total, open, done, and by_status breakdowns")
        void shouldReturnDetailedTaskStats() {
            // total = 12, done (status=3) = 4
            when(taskMapper.selectCount(any(LambdaQueryWrapper.class)))
                    .thenReturn(12L)
                    .thenReturn(4L);

            Map<String, Object> stats = analyticsService.getTaskStats(PROJECT_ID);

            assertThat(stats).containsKey("total");
            assertThat(stats).containsKey("open");
            assertThat(stats).containsKey("done");
            assertThat(stats).containsKey("by_status");

            assertThat(stats.get("total")).isEqualTo(12L);
            assertThat(stats.get("done")).isEqualTo(4L);
            assertThat(stats.get("open")).isEqualTo(8L); // 12 - 4
            assertThat(stats.get("by_status")).isInstanceOf(Map.class);
        }

        @Test
        @DisplayName("should return zeroes when no tasks")
        void shouldReturnZeroes_whenNoTasks() {
            when(taskMapper.selectCount(any(LambdaQueryWrapper.class))).thenReturn(0L);

            Map<String, Object> stats = analyticsService.getTaskStats(PROJECT_ID);

            assertThat(stats.get("total")).isEqualTo(0L);
            assertThat(stats.get("open")).isEqualTo(0L);
            assertThat(stats.get("done")).isEqualTo(0L);
        }
    }

    @Nested
    @DisplayName("getTestCaseReusability")
    class GetTestCaseReusability {

        @Test
        @DisplayName("should return zero rate when no test cases")
        void shouldReturnZeroRate_whenNoTestCases() {
            when(testCaseMapper.selectCount(any(LambdaQueryWrapper.class))).thenReturn(0L);

            Map<String, Object> result = analyticsService.getTestCaseReusability(PROJECT_ID);

            assertThat(result.get("total")).isEqualTo(0L);
            assertThat(result.get("reusable_rate")).isEqualTo(0.0);
        }

        @Test
        @DisplayName("should calculate reusability rate as passed / total when test cases exist")
        void shouldCalculateReusabilityRate_whenTestCasesExist() {
            // total = 10, passed (status=3) = 7 -> rate = 0.7
            when(testCaseMapper.selectCount(any(LambdaQueryWrapper.class)))
                    .thenReturn(10L)
                    .thenReturn(7L);

            Map<String, Object> result = analyticsService.getTestCaseReusability(PROJECT_ID);

            assertThat(result.get("total")).isEqualTo(10L);
            assertThat(result).containsKey("reusable_rate");
            double rate = (Double) result.get("reusable_rate");
            assertThat(rate).isBetween(0.0, 1.0);
            assertThat(rate).isEqualTo(0.7);
        }

        @Test
        @DisplayName("should return rate of 1.0 when all test cases passed")
        void shouldReturnFullRate_whenAllPassed() {
            // total = 5, passed = 5
            when(testCaseMapper.selectCount(any(LambdaQueryWrapper.class)))
                    .thenReturn(5L)
                    .thenReturn(5L);

            Map<String, Object> result = analyticsService.getTestCaseReusability(PROJECT_ID);

            assertThat(result.get("reusable_rate")).isEqualTo(1.0);
        }
    }
}
