package com.promanage.api.controller;

import com.promanage.api.exception.GlobalExceptionHandler;
import com.promanage.common.entity.User;
import com.promanage.service.IBugService;
import com.promanage.service.IProjectService;
import com.promanage.service.IUserService;
import com.promanage.service.entity.Bug;
import com.promanage.service.entity.BugActivity;
import com.promanage.service.mapper.BugActivityMapper;
import com.promanage.service.mapper.BugMapper;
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
import static org.mockito.ArgumentMatchers.eq;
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
 * BugController ABAC（项目成员校验）回归测试 — M2-03c。
 * <p>
 * 验证：非项目成员访问/变更缺陷时，应被拦截并返回 HTTP 403（NOT_PROJECT_MEMBER）；
 * 同时验证租户隔离修复（organizationId 不再硬编码 1L）。
 * </p>
 */
@ExtendWith(MockitoExtension.class)
class BugControllerTest {

    private static final Long USER_ID = 7L;
    private static final Long ORG_ID = 42L;
    private static final Long PROJECT_A = 10L;
    private static final Long PROJECT_B = 20L; // 用户非成员的项目

    @Mock
    private BugMapper bugMapper;

    @Mock
    private BugActivityMapper bugActivityMapper;

    @Mock
    private IBugService bugService;

    @Mock
    private IProjectService projectService;

    @Mock
    private IUserService userService;

    @InjectMocks
    private BugController bugController;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(bugController)
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();

        UsernamePasswordAuthenticationToken auth =
                new UsernamePasswordAuthenticationToken(
                        "tester", null,
                        Collections.singletonList(new SimpleGrantedAuthority("ROLE_USER")));
        auth.setDetails(java.util.Map.of("userId", USER_ID));
        SecurityContextHolder.getContext().setAuthentication(auth);

        // 当前用户实体（含 organizationId，验证租户隔离）
        User currentUser = new User();
        currentUser.setId(USER_ID);
        currentUser.setOrganizationId(ORG_ID);
        lenient().when(userService.getById(USER_ID)).thenReturn(currentUser);

        // 用户是项目A的成员，不是项目B的成员
        lenient().when(projectService.isMember(PROJECT_A, USER_ID)).thenReturn(true);
        lenient().when(projectService.isMember(PROJECT_B, USER_ID)).thenReturn(false);
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    private Bug bugInProject(Long projectId) {
        Bug bug = new Bug();
        bug.setId(1L);
        bug.setProjectId(projectId);
        bug.setTitle("a bug");
        bug.setStatus(0);
        // severity/priority 必填：toCompat 使用不可变 Map.of，null 键会 NPE（既有约束）
        bug.setSeverity(3);
        bug.setPriority(2);
        return bug;
    }

    // ===== 越权应 403 =====

    @Test
    @DisplayName("非项目成员获取缺陷列表应返回403")
    void getBugs_notMember_shouldReturn403() throws Exception {
        mockMvc.perform(get("/api/v1/test/bugs").param("projectId", PROJECT_B.toString()))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(4003));
        verify(bugMapper, never()).selectList(org.mockito.ArgumentMatchers.any());
    }

    @Test
    @DisplayName("非项目成员获取缺陷详情应返回403")
    void getBug_notMember_shouldReturn403() throws Exception {
        when(bugService.getBugById(1L)).thenReturn(bugInProject(PROJECT_B));
        mockMvc.perform(get("/api/v1/test/bugs/{id}", 1L))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(4003));
    }

    @Test
    @DisplayName("非项目成员创建缺陷应返回403")
    void createBug_notMember_shouldReturn403() throws Exception {
        mockMvc.perform(post("/api/v1/test/bugs")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"x\",\"projectId\":" + PROJECT_B + "}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(4003));
        verify(bugService, never()).createBug(any(Bug.class), anyLong());
    }

    @Test
    @DisplayName("创建缺陷未传 projectId 应返回参数错误（不再默认1L）")
    void createBug_noProjectId_shouldFail() throws Exception {
        mockMvc.perform(post("/api/v1/test/bugs")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"x\"}"))
                .andExpect(status().isBadRequest());
        verify(bugService, never()).createBug(any(Bug.class), anyLong());
    }

    @Test
    @DisplayName("非项目成员更新缺陷应返回403")
    void updateBug_notMember_shouldReturn403() throws Exception {
        when(bugService.getBugById(1L)).thenReturn(bugInProject(PROJECT_B));
        mockMvc.perform(put("/api/v1/test/bugs/{id}", 1L)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"new\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(4003));
        verify(bugService, never()).updateBug(anyLong(), any(Bug.class), anyLong());
    }

    @Test
    @DisplayName("非项目成员删除缺陷应返回403")
    void deleteBug_notMember_shouldReturn403() throws Exception {
        when(bugService.getBugById(1L)).thenReturn(bugInProject(PROJECT_B));
        mockMvc.perform(delete("/api/v1/test/bugs/{id}", 1L))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(4003));
        verify(bugService, never()).deleteBug(anyLong(), anyLong());
    }

    @Test
    @DisplayName("非项目成员批量删除缺陷应返回403")
    void batchDeleteBugs_notMember_shouldReturn403() throws Exception {
        when(bugService.getBugById(1L)).thenReturn(bugInProject(PROJECT_B));
        mockMvc.perform(post("/api/v1/test/bugs/batch-delete")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"ids\":[1]}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(4003));
        verify(bugMapper, never()).deleteById(anyLong());
    }

    @Test
    @DisplayName("非项目成员获取缺陷评论应返回403")
    void getBugComments_notMember_shouldReturn403() throws Exception {
        when(bugService.getBugById(1L)).thenReturn(bugInProject(PROJECT_B));
        mockMvc.perform(get("/api/v1/test/bugs/{bugId}/comments", 1L))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(4003));
    }

    @Test
    @DisplayName("非项目成员发表缺陷评论应返回403")
    void addBugComment_notMember_shouldReturn403() throws Exception {
        when(bugService.getBugById(1L)).thenReturn(bugInProject(PROJECT_B));
        mockMvc.perform(post("/api/v1/test/bugs/{bugId}/comments", 1L)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"content\":\"hi\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(4003));
        verify(bugActivityMapper, never()).insert(any(BugActivity.class));
    }

    // ===== 成员应放行 + 租户隔离（orgId 取自当前用户，非1L）=====

    @Test
    @DisplayName("项目成员获取缺陷详情应返回200（成员放行）")
    void getBug_member_shouldReturn200() throws Exception {
        Bug bug = bugInProject(PROJECT_A);
        bug.setId(55L);
        when(bugService.getBugById(55L)).thenReturn(bug);
        when(bugService.listBugActivities(any())).thenReturn(Collections.emptyList());
        mockMvc.perform(get("/api/v1/test/bugs/{id}", 55L))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.id").value(55));
    }

    @Test
    @DisplayName("项目成员创建缺陷时 organizationId 应取当前用户的组织（非1L）")
    void createBug_member_usesCurrentUserOrgId() throws Exception {
        org.mockito.ArgumentCaptor<Bug> captor = org.mockito.ArgumentCaptor.forClass(Bug.class);
        // Controller 通过 IBugService.createBug 委托写入；捕获传入的 Bug 实体
        doReturn(new Bug()).when(bugService).createBug(captor.capture(), eq(USER_ID));

        mockMvc.perform(post("/api/v1/test/bugs")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"new bug\",\"projectId\":" + PROJECT_A + "}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200));

        // 关键断言：Controller 仍按当前用户解析 organizationId（交由 Service 落库前由 TenantContext 兜底）
        Bug toCreate = captor.getValue();
        org.junit.jupiter.api.Assertions.assertEquals(ORG_ID, toCreate.getOrganizationId());
        org.junit.jupiter.api.Assertions.assertEquals(PROJECT_A, toCreate.getProjectId());
    }
}
