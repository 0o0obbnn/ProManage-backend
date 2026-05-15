package com.promanage.api.controller;

import com.promanage.api.exception.GlobalExceptionHandler;
import com.promanage.common.entity.User;
import com.promanage.infrastructure.security.SecurityUtils;
import com.promanage.service.entity.ChangeRequestImpact;
import com.promanage.service.service.IChangeRequestService;
import com.promanage.service.service.IUserService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.time.LocalDateTime;
import java.util.List;

import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Tests for ChangeRequestController impact analysis and validation endpoints.
 * Validates that the API response exposes entity type, confidence score,
 * impact level, verification state, and analysis explanation.
 * <p>
 * Uses standalone MockMvc setup to avoid loading the full Spring context.
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("ChangeRequestController - impact analysis API contract")
class ChangeRequestControllerTest {

    private MockMvc mockMvc;

    @Mock
    private IChangeRequestService changeRequestService;

    @Mock
    private IUserService userService;

    @InjectMocks
    private ChangeRequestController changeRequestController;

    private static final Long CR_ID = 1L;
    private static final Long USER_ID = 100L;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(changeRequestController)
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    private ChangeRequestImpact createSampleImpact(Long id, String entityType,
                                                    String impactLevel, double confidence) {
        ChangeRequestImpact impact = new ChangeRequestImpact();
        impact.setId(id);
        impact.setChangeRequestId(CR_ID);
        impact.setEntityType(entityType);
        impact.setEntityId(100L + id);
        impact.setEntityTitle("Sample " + entityType + " Title");
        impact.setImpactLevel(impactLevel);
        impact.setImpactDescription("Change may affect this " + entityType.toLowerCase());
        impact.setConfidenceScore(confidence);
        impact.setIsVerified(false);
        impact.setVerifiedBy(null);
        impact.setVerifiedAt(null);
        impact.setAnalysisVersion("v3.0");
        impact.setAnalysisDetails("{\"version\":\"v3.0\",\"algorithm\":\"keyword_overlap_with_dependency_chain\",\"matchedSignals\":[\"keyword_overlap:auth\"],\"entityType\":\"" + entityType + "\"}");
        impact.setIsValid(true);
        return impact;
    }

    // =========================================================================
    // GET /change-requests/{id}/impact-analysis
    // =========================================================================

    @Nested
    @DisplayName("GET /change-requests/{id}/impact-analysis")
    class GetImpactAnalysisTest {

        @Test
        @DisplayName("should expose entityType, confidenceScore, impactLevel in response")
        void shouldExposeCoreFields() throws Exception {
            ChangeRequestImpact impact = createSampleImpact(1L, "TASK", "HIGH", 0.85);

            try (MockedStatic<SecurityUtils> securityUtils = mockStatic(SecurityUtils.class)) {
                securityUtils.when(SecurityUtils::getCurrentUserId).thenReturn(java.util.Optional.of(USER_ID));
                when(changeRequestService.hasChangeRequestViewPermission(eq(CR_ID), eq(USER_ID)))
                        .thenReturn(true);
                when(changeRequestService.getChangeRequestImpacts(CR_ID))
                        .thenReturn(List.of(impact));

                mockMvc.perform(get("/api/v1/change-requests/{id}/impact-analysis", CR_ID))
                        .andExpect(status().isOk())
                        .andExpect(jsonPath("$.code").value(200))
                        .andExpect(jsonPath("$.data").isArray())
                        .andExpect(jsonPath("$.data.length()").value(1))
                        .andExpect(jsonPath("$.data[0].entityType").value("TASK"))
                        .andExpect(jsonPath("$.data[0].confidenceScore").value(0.85))
                        .andExpect(jsonPath("$.data[0].impactLevel").value("HIGH"))
                        .andExpect(jsonPath("$.data[0].entityTitle").value("Sample TASK Title"))
                        .andExpect(jsonPath("$.data[0].impactDescription").isString());
            }
        }

        @Test
        @DisplayName("should expose verification state (isVerified, verifiedBy, verifiedAt)")
        void shouldExposeVerificationState() throws Exception {
            ChangeRequestImpact impact = createSampleImpact(1L, "DOCUMENT", "MEDIUM", 0.65);
            impact.setIsVerified(true);
            impact.setVerifiedBy(5L);
            impact.setVerifiedAt(LocalDateTime.of(2025, 10, 15, 10, 0));

            User verifier = new User();
            verifier.setRealName("张三");
            when(userService.getById(5L)).thenReturn(verifier);

            try (MockedStatic<SecurityUtils> securityUtils = mockStatic(SecurityUtils.class)) {
                securityUtils.when(SecurityUtils::getCurrentUserId).thenReturn(java.util.Optional.of(USER_ID));
                when(changeRequestService.hasChangeRequestViewPermission(eq(CR_ID), eq(USER_ID)))
                        .thenReturn(true);
                when(changeRequestService.getChangeRequestImpacts(CR_ID))
                        .thenReturn(List.of(impact));

                mockMvc.perform(get("/api/v1/change-requests/{id}/impact-analysis", CR_ID))
                        .andExpect(status().isOk())
                        .andExpect(jsonPath("$.data[0].isVerified").value(true))
                        .andExpect(jsonPath("$.data[0].verifiedBy").value("张三"))
                        .andExpect(jsonPath("$.data[0].verifiedAt").isNotEmpty());
            }
        }

        @Test
        @DisplayName("should expose analysisVersion, analysisDetails, and analysisExplanation")
        void shouldExposeAnalysisMetadata() throws Exception {
            ChangeRequestImpact impact = createSampleImpact(1L, "TASK", "HIGH", 0.85);

            try (MockedStatic<SecurityUtils> securityUtils = mockStatic(SecurityUtils.class)) {
                securityUtils.when(SecurityUtils::getCurrentUserId).thenReturn(java.util.Optional.of(USER_ID));
                when(changeRequestService.hasChangeRequestViewPermission(eq(CR_ID), eq(USER_ID)))
                        .thenReturn(true);
                when(changeRequestService.getChangeRequestImpacts(CR_ID))
                        .thenReturn(List.of(impact));

                mockMvc.perform(get("/api/v1/change-requests/{id}/impact-analysis", CR_ID))
                        .andExpect(status().isOk())
                        .andExpect(jsonPath("$.data[0].analysisVersion").value("v3.0"))
                        .andExpect(jsonPath("$.data[0].analysisDetails").isString())
                        .andExpect(jsonPath("$.data[0].analysisExplanation").isString())
                        .andExpect(jsonPath("$.data[0].analysisExplanation").value(
                                org.hamcrest.Matchers.containsString("v3.0")));
            }
        }

        @Test
        @DisplayName("should expose isValid field")
        void shouldExposeIsValid() throws Exception {
            ChangeRequestImpact impact = createSampleImpact(1L, "TASK", "LOW", 0.35);

            try (MockedStatic<SecurityUtils> securityUtils = mockStatic(SecurityUtils.class)) {
                securityUtils.when(SecurityUtils::getCurrentUserId).thenReturn(java.util.Optional.of(USER_ID));
                when(changeRequestService.hasChangeRequestViewPermission(eq(CR_ID), eq(USER_ID)))
                        .thenReturn(true);
                when(changeRequestService.getChangeRequestImpacts(CR_ID))
                        .thenReturn(List.of(impact));

                mockMvc.perform(get("/api/v1/change-requests/{id}/impact-analysis", CR_ID))
                        .andExpect(status().isOk())
                        .andExpect(jsonPath("$.data[0].isValid").value(true));
            }
        }

        @Test
        @DisplayName("should return empty array when no impacts exist")
        void shouldReturnEmptyArray() throws Exception {
            try (MockedStatic<SecurityUtils> securityUtils = mockStatic(SecurityUtils.class)) {
                securityUtils.when(SecurityUtils::getCurrentUserId).thenReturn(java.util.Optional.of(USER_ID));
                when(changeRequestService.hasChangeRequestViewPermission(eq(CR_ID), eq(USER_ID)))
                        .thenReturn(true);
                when(changeRequestService.getChangeRequestImpacts(CR_ID))
                        .thenReturn(List.of());

                mockMvc.perform(get("/api/v1/change-requests/{id}/impact-analysis", CR_ID))
                        .andExpect(status().isOk())
                        .andExpect(jsonPath("$.data").isArray())
                        .andExpect(jsonPath("$.data.length()").value(0));
            }
        }

        @Test
        @DisplayName("should return multiple impact entries")
        void shouldReturnMultipleImpacts() throws Exception {
            ChangeRequestImpact highImpact = createSampleImpact(1L, "TASK", "HIGH", 0.9);
            ChangeRequestImpact medImpact = createSampleImpact(2L, "DOCUMENT", "MEDIUM", 0.6);
            ChangeRequestImpact lowImpact = createSampleImpact(3L, "TEST_CASE", "LOW", 0.35);

            try (MockedStatic<SecurityUtils> securityUtils = mockStatic(SecurityUtils.class)) {
                securityUtils.when(SecurityUtils::getCurrentUserId).thenReturn(java.util.Optional.of(USER_ID));
                when(changeRequestService.hasChangeRequestViewPermission(eq(CR_ID), eq(USER_ID)))
                        .thenReturn(true);
                when(changeRequestService.getChangeRequestImpacts(CR_ID))
                        .thenReturn(List.of(highImpact, medImpact, lowImpact));

                mockMvc.perform(get("/api/v1/change-requests/{id}/impact-analysis", CR_ID))
                        .andExpect(status().isOk())
                        .andExpect(jsonPath("$.data.length()").value(3))
                        .andExpect(jsonPath("$.data[0].confidenceScore").value(0.9))
                        .andExpect(jsonPath("$.data[1].confidenceScore").value(0.6))
                        .andExpect(jsonPath("$.data[2].confidenceScore").value(0.35));
            }
        }
    }

    // =========================================================================
    // POST /change-requests/{id}/impact-analysis
    // =========================================================================

    @Nested
    @DisplayName("POST /change-requests/{id}/impact-analysis")
    class PostImpactAnalysisTest {

        @Test
        @DisplayName("should execute analysis and return results with all contract fields")
        void shouldExecuteAnalysis_andReturnResults() throws Exception {
            ChangeRequestImpact impact = createSampleImpact(10L, "TASK", "HIGH", 0.88);

            try (MockedStatic<SecurityUtils> securityUtils = mockStatic(SecurityUtils.class)) {
                securityUtils.when(SecurityUtils::getCurrentUserId).thenReturn(java.util.Optional.of(USER_ID));
                when(changeRequestService.hasChangeRequestPermission(eq(CR_ID), eq(USER_ID)))
                        .thenReturn(true);
                when(changeRequestService.analyzeChangeRequestImpact(eq(CR_ID), eq(true)))
                        .thenReturn(List.of(impact));

                mockMvc.perform(post("/api/v1/change-requests/{id}/impact-analysis", CR_ID)
                                .param("forceRefresh", "true"))
                        .andExpect(status().isOk())
                        .andExpect(jsonPath("$.code").value(200))
                        .andExpect(jsonPath("$.data").isArray())
                        .andExpect(jsonPath("$.data[0].entityType").value("TASK"))
                        .andExpect(jsonPath("$.data[0].confidenceScore").value(0.88))
                        .andExpect(jsonPath("$.data[0].impactLevel").value("HIGH"))
                        .andExpect(jsonPath("$.data[0].analysisVersion").value("v3.0"))
                        .andExpect(jsonPath("$.data[0].analysisExplanation").isString());
            }
        }

        @Test
        @DisplayName("should default forceRefresh to false")
        void shouldDefaultForceRefresh_toFalse() throws Exception {
            ChangeRequestImpact impact = createSampleImpact(10L, "DOCUMENT", "MEDIUM", 0.55);

            try (MockedStatic<SecurityUtils> securityUtils = mockStatic(SecurityUtils.class)) {
                securityUtils.when(SecurityUtils::getCurrentUserId).thenReturn(java.util.Optional.of(USER_ID));
                when(changeRequestService.hasChangeRequestPermission(eq(CR_ID), eq(USER_ID)))
                        .thenReturn(true);
                when(changeRequestService.analyzeChangeRequestImpact(eq(CR_ID), eq(false)))
                        .thenReturn(List.of(impact));

                mockMvc.perform(post("/api/v1/change-requests/{id}/impact-analysis", CR_ID))
                        .andExpect(status().isOk())
                        .andExpect(jsonPath("$.data[0].entityType").value("DOCUMENT"));
            }
        }
    }

    // =========================================================================
    // Analysis explanation content tests
    // =========================================================================

    @Nested
    @DisplayName("analysisExplanation content")
    class AnalysisExplanationTest {

        @Test
        @DisplayName("should mention task in explanation for task impacts")
        void shouldMentionTask_forTaskImpacts() throws Exception {
            ChangeRequestImpact impact = createSampleImpact(1L, "TASK", "MEDIUM", 0.65);

            try (MockedStatic<SecurityUtils> securityUtils = mockStatic(SecurityUtils.class)) {
                securityUtils.when(SecurityUtils::getCurrentUserId).thenReturn(java.util.Optional.of(USER_ID));
                when(changeRequestService.hasChangeRequestViewPermission(eq(CR_ID), eq(USER_ID)))
                        .thenReturn(true);
                when(changeRequestService.getChangeRequestImpacts(CR_ID))
                        .thenReturn(List.of(impact));

                mockMvc.perform(get("/api/v1/change-requests/{id}/impact-analysis", CR_ID))
                        .andExpect(status().isOk())
                        .andExpect(jsonPath("$.data[0].analysisExplanation").value(
                                org.hamcrest.Matchers.containsString("任务")));
            }
        }

        @Test
        @DisplayName("should mention document in explanation for document impacts")
        void shouldMentionDocument_forDocImpacts() throws Exception {
            ChangeRequestImpact impact = createSampleImpact(1L, "DOCUMENT", "LOW", 0.35);

            try (MockedStatic<SecurityUtils> securityUtils = mockStatic(SecurityUtils.class)) {
                securityUtils.when(SecurityUtils::getCurrentUserId).thenReturn(java.util.Optional.of(USER_ID));
                when(changeRequestService.hasChangeRequestViewPermission(eq(CR_ID), eq(USER_ID)))
                        .thenReturn(true);
                when(changeRequestService.getChangeRequestImpacts(CR_ID))
                        .thenReturn(List.of(impact));

                mockMvc.perform(get("/api/v1/change-requests/{id}/impact-analysis", CR_ID))
                        .andExpect(status().isOk())
                        .andExpect(jsonPath("$.data[0].analysisExplanation").value(
                                org.hamcrest.Matchers.containsString("文档")));
            }
        }

        @Test
        @DisplayName("should include confidence level guidance in explanation for HIGH")
        void shouldIncludeConfidenceGuidance() throws Exception {
            ChangeRequestImpact high = createSampleImpact(1L, "TASK", "HIGH", 0.85);

            try (MockedStatic<SecurityUtils> securityUtils = mockStatic(SecurityUtils.class)) {
                securityUtils.when(SecurityUtils::getCurrentUserId).thenReturn(java.util.Optional.of(USER_ID));
                when(changeRequestService.hasChangeRequestViewPermission(eq(CR_ID), eq(USER_ID)))
                        .thenReturn(true);
                when(changeRequestService.getChangeRequestImpacts(CR_ID))
                        .thenReturn(List.of(high));

                mockMvc.perform(get("/api/v1/change-requests/{id}/impact-analysis", CR_ID))
                        .andExpect(status().isOk())
                        .andExpect(jsonPath("$.data[0].analysisExplanation").value(
                                org.hamcrest.Matchers.containsString("较高")));
            }
        }

        @Test
        @DisplayName("should mention verification status in explanation when verified")
        void shouldMentionVerification_whenVerified() throws Exception {
            ChangeRequestImpact impact = createSampleImpact(1L, "TASK", "MEDIUM", 0.65);
            impact.setIsVerified(true);

            try (MockedStatic<SecurityUtils> securityUtils = mockStatic(SecurityUtils.class)) {
                securityUtils.when(SecurityUtils::getCurrentUserId).thenReturn(java.util.Optional.of(USER_ID));
                when(changeRequestService.hasChangeRequestViewPermission(eq(CR_ID), eq(USER_ID)))
                        .thenReturn(true);
                when(changeRequestService.getChangeRequestImpacts(CR_ID))
                        .thenReturn(List.of(impact));

                mockMvc.perform(get("/api/v1/change-requests/{id}/impact-analysis", CR_ID))
                        .andExpect(status().isOk())
                        .andExpect(jsonPath("$.data[0].analysisExplanation").value(
                                org.hamcrest.Matchers.containsString("人工验证")));
            }
        }

        @Test
        @DisplayName("should include test case in explanation for TEST_CASE impacts")
        void shouldIncludeTestCase_forTestCaseImpacts() throws Exception {
            ChangeRequestImpact impact = createSampleImpact(1L, "TEST_CASE", "LOW", 0.35);

            try (MockedStatic<SecurityUtils> securityUtils = mockStatic(SecurityUtils.class)) {
                securityUtils.when(SecurityUtils::getCurrentUserId).thenReturn(java.util.Optional.of(USER_ID));
                when(changeRequestService.hasChangeRequestViewPermission(eq(CR_ID), eq(USER_ID)))
                        .thenReturn(true);
                when(changeRequestService.getChangeRequestImpacts(CR_ID))
                        .thenReturn(List.of(impact));

                mockMvc.perform(get("/api/v1/change-requests/{id}/impact-analysis", CR_ID))
                        .andExpect(status().isOk())
                        .andExpect(jsonPath("$.data[0].analysisExplanation").value(
                                org.hamcrest.Matchers.containsString("测试用例")));
            }
        }
    }
}
