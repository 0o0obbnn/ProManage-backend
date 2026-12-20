package com.promanage.api.controller;

import com.promanage.api.exception.GlobalExceptionHandler;
import com.promanage.common.entity.User;
import com.promanage.service.IProjectService;
import com.promanage.service.ITestPlanService;
import com.promanage.service.IUserService;
import com.promanage.service.entity.TestPlan;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.Collections;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * TestPlanController ABAC（项目成员校验）回归测试 — M2-03c。
 * <p>
 * 验证：非项目成员访问/变更测试计划时，应被拦截并返回 HTTP 403（NOT_PROJECT_MEMBER）；
 * 同时验证租户隔离修复（organizationId 不再硬编码 1L）。
 * </p>
 * <p>
 * SP-7 阶段2：Controller 改走 {@link ITestPlanService}（承重墙§2.2），
 * 本测试 mock 同步改为 ITestPlanService（IService CRUD：getById/save/updateById/removeById + listByProjectId）。
 * </p>
 */
@ExtendWith(MockitoExtension.class)
class TestPlanControllerTest {

    private static final Long USER_ID = 7L;
    private static final Long ORG_ID = 42L;
    private static final Long PROJECT_A = 10L;
    private static final Long PROJECT_B = 20L; // 用户非成员的项目

    @Mock
    private ITestPlanService testPlanService;

    @Mock
    private IProjectService projectService;

    @Mock
    private IUserService userService;

    @InjectMocks
    private TestPlanController testPlanController;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(testPlanController)
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();

        UsernamePasswordAuthenticationToken auth =
                new UsernamePasswordAuthenticationToken(
                        "tester", null,
                        Collections.singletonList(new SimpleGrantedAuthority("ROLE_USER")));
        auth.setDetails(java.util.Map.of("userId", USER_ID));
        SecurityContextHolder.getContext().setAuthentication(auth);

        User currentUser = new User();
        currentUser.setId(USER_ID);
        currentUser.setOrganizationId(ORG_ID);
        lenient().when(userService.getById(USER_ID)).thenReturn(currentUser);

        lenient().when(projectService.isMember(PROJECT_A, USER_ID)).thenReturn(true);
        lenient().when(projectService.isMember(PROJECT_B, USER_ID)).thenReturn(false);
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    private TestPlan planInProject(Long projectId) {
        TestPlan plan = new TestPlan();
        plan.setId(1L);
        plan.setProjectId(projectId);
        plan.setName("a plan");
        plan.setStatus(0);
        return plan;
    }

    // ===== 越权应 403 =====

    @Test
    @DisplayName("非项目成员获取测试计划列表应返回403")
    void getTestPlans_notMember_shouldReturn403() throws Exception {
        mockMvc.perform(get("/api/v1/test/plans").param("projectId", PROJECT_B.toString()))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(4003));
        verify(testPlanService, never()).listByProjectId(anyLong());
    }

    @Test
    @DisplayName("非项目成员获取测试计划详情应返回403")
    void getTestPlan_notMember_shouldReturn403() throws Exception {
        when(testPlanService.getById(1L)).thenReturn(planInProject(PROJECT_B));
        mockMvc.perform(get("/api/v1/test/plans/{id}", 1L))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(4003));
    }

    @Test
    @DisplayName("非项目成员创建测试计划应返回403")
    void createTestPlan_notMember_shouldReturn403() throws Exception {
        mockMvc.perform(post("/api/v1/test/plans")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"p\",\"projectId\":" + PROJECT_B + "}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(4003));
        verify(testPlanService, never()).save(any(TestPlan.class));
    }

    @Test
    @DisplayName("创建测试计划未传 projectId 应返回参数错误（不再默认1L）")
    void createTestPlan_noProjectId_shouldFail() throws Exception {
        mockMvc.perform(post("/api/v1/test/plans")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"p\"}"))
                .andExpect(status().isBadRequest());
        verify(testPlanService, never()).save(any(TestPlan.class));
    }

    @Test
    @DisplayName("非项目成员更新测试计划应返回403")
    void updateTestPlan_notMember_shouldReturn403() throws Exception {
        when(testPlanService.getById(1L)).thenReturn(planInProject(PROJECT_B));
        mockMvc.perform(put("/api/v1/test/plans/{id}", 1L)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"new\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(4003));
        verify(testPlanService, never()).updateById(any(TestPlan.class));
    }

    @Test
    @DisplayName("非项目成员删除测试计划应返回403")
    void deleteTestPlan_notMember_shouldReturn403() throws Exception {
        when(testPlanService.getById(1L)).thenReturn(planInProject(PROJECT_B));
        mockMvc.perform(delete("/api/v1/test/plans/{id}", 1L))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(4003));
        verify(testPlanService, never()).removeById(anyLong());
    }

    // ===== 成员应放行 + 租户隔离（orgId 取自当前用户，非1L）=====

    @Test
    @DisplayName("项目成员获取测试计划列表应返回200")
    void getTestPlans_member_shouldReturn200() throws Exception {
        when(testPlanService.listByProjectId(anyLong())).thenReturn(Collections.emptyList());
        mockMvc.perform(get("/api/v1/test/plans").param("projectId", PROJECT_A.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200));
    }

    @Test
    @DisplayName("项目成员创建测试计划时 organizationId 应取当前用户的组织（非1L）")
    void createTestPlan_member_usesCurrentUserOrgId() throws Exception {
        org.mockito.ArgumentCaptor<TestPlan> captor = org.mockito.ArgumentCaptor.forClass(TestPlan.class);
        // IService.save 返回 boolean；用 doReturn 规避 save(T) vs save(Collection) 重载歧义
        doReturn(true).when(testPlanService).save(captor.capture());

        mockMvc.perform(post("/api/v1/test/plans")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"new plan\",\"projectId\":" + PROJECT_A + "}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200));

        TestPlan inserted = captor.getValue();
        org.junit.jupiter.api.Assertions.assertEquals(ORG_ID, inserted.getOrganizationId());
        org.junit.jupiter.api.Assertions.assertEquals(PROJECT_A, inserted.getProjectId());
    }
}
