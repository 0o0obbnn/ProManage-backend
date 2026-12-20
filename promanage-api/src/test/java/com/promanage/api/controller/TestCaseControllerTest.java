package com.promanage.api.controller;

import com.promanage.api.exception.GlobalExceptionHandler;
import com.promanage.api.dto.request.CreateTestCaseRequest;
import com.promanage.api.dto.request.UpdateTestCaseRequest;
import com.promanage.api.dto.response.TestCaseResponse;
import com.promanage.api.dto.response.TestCaseDetailResponse;
import com.promanage.common.result.PageResult;
import com.promanage.service.entity.TestCase;
import com.promanage.service.ITestCaseService;
import com.promanage.service.IUserService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.Collections;
import java.util.List;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class TestCaseControllerTest {

    @Mock
    private ITestCaseService testCaseService;

    @Mock
    private IUserService userService;

    @InjectMocks
    private TestCaseController testCaseController;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(testCaseController)
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();

        UsernamePasswordAuthenticationToken authentication =
                new UsernamePasswordAuthenticationToken(
                        "testUser",
                        null,
                        Collections.singletonList(new SimpleGrantedAuthority("ROLE_USER"))
                );
        authentication.setDetails(java.util.Map.of("userId", 1L));
        SecurityContextHolder.getContext().setAuthentication(authentication);

        // Lenient stubs to prevent NullPointerException during test case conversion
        Mockito.lenient().when(testCaseService.listTestCaseExecutionHistory(anyLong(), anyInt(), anyInt()))
                .thenReturn(PageResult.of(Collections.emptyList(), 0L, 1, 10));

        ITestCaseService.TestCaseExecutionStatistics stats = new ITestCaseService.TestCaseExecutionStatistics();
        stats.setTotalExecutions(0);
        stats.setPassCount(0);
        stats.setFailCount(0);
        stats.setBlockCount(0);
        stats.setSkipCount(0);
        stats.setPassRate(0.0);
        Mockito.lenient().when(testCaseService.getTestCaseExecutionStatistics(anyLong()))
                .thenReturn(stats);
    }

    @AfterEach
    void clearContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void getTestCases_shouldReturnList() throws Exception {
        TestCase testCaseObj = new TestCase();
        testCaseObj.setId(101L);
        testCaseObj.setTitle("Test Case 101");
        testCaseObj.setProjectId(1L);

        when(testCaseService.hasProjectTestCaseViewPermission(eq(1L), eq(1L))).thenReturn(true);
        when(testCaseService.listTestCases(eq(1L), eq(1), eq(20), any(), any(), any(), any(), any(), any(), any(), any()))
                .thenReturn(PageResult.of(List.of(testCaseObj), 1L, 1, 20));

        mockMvc.perform(get("/api/v1/projects/1/test-cases")
                        .param("page", "1")
                        .param("size", "20"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data").exists());
    }

    @Test
    void getTestCaseById_shouldReturnDetails() throws Exception {
        TestCase testCaseObj = new TestCase();
        testCaseObj.setId(101L);
        testCaseObj.setTitle("Detailed Test Case");

        when(testCaseService.hasTestCaseViewPermission(eq(101L), eq(1L))).thenReturn(true);
        when(testCaseService.getTestCaseById(eq(101L))).thenReturn(testCaseObj);

        mockMvc.perform(get("/api/v1/test-cases/101"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.id").value(101))
                .andExpect(jsonPath("$.data.title").value("Detailed Test Case"));
    }

    @Test
    void createTestCase_shouldReturnCreated() throws Exception {
        TestCase testCaseObj = new TestCase();
        testCaseObj.setId(102L);
        testCaseObj.setTitle("New Test Case");

        when(testCaseService.hasProjectTestCaseCreatePermission(eq(1L), eq(1L))).thenReturn(true);
        when(testCaseService.createTestCase(any(TestCase.class))).thenReturn(102L);
        when(testCaseService.getTestCaseById(eq(102L))).thenReturn(testCaseObj);

        mockMvc.perform(post("/api/v1/projects/1/test-cases")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "title": "New Test Case",
                                    "type": "Functional",
                                    "priority": 2,
                                    "preconditions": "Login successfully",
                                    "steps": "1. Go to homepage\\n2. Click login",
                                    "expectedResult": "Should display homepage dashboard"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.id").value(102))
                .andExpect(jsonPath("$.data.title").value("New Test Case"));
    }

    @Test
    void deleteTestCase_shouldReturnSuccess() throws Exception {
        when(testCaseService.hasTestCaseDeletePermission(eq(101L), eq(1L))).thenReturn(true);

        mockMvc.perform(delete("/api/v1/test-cases/101"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200));
    }
}
