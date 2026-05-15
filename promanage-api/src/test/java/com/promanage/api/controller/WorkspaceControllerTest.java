package com.promanage.api.controller;

import com.promanage.api.exception.GlobalExceptionHandler;
import com.promanage.common.entity.User;
import com.promanage.infrastructure.security.SecurityUtils;
import com.promanage.service.IProjectService;
import com.promanage.service.entity.ChangeRequest;
import com.promanage.service.entity.Project;
import com.promanage.service.entity.ProjectActivity;
import com.promanage.service.mapper.ChangeRequestMapper;
import com.promanage.service.mapper.ProjectActivityMapper;
import com.promanage.service.mapper.ProjectMapper;
import com.promanage.service.mapper.TaskMapper;
import com.promanage.service.mapper.NotificationMapper;
import com.promanage.service.mapper.DocumentMapper;
import com.promanage.service.service.IDocumentAccessLogService;
import com.promanage.service.service.IUserService;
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

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
@DisplayName("WorkspaceController - my-change-requests and subscription-feed endpoint tests")
class WorkspaceControllerTest {

    private static final Long CURRENT_USER_ID = 99L;

    private MockMvc mockMvc;

    @Mock
    private TaskMapper taskMapper;
    @Mock
    private NotificationMapper notificationMapper;
    @Mock
    private ChangeRequestMapper changeRequestMapper;
    @Mock
    private DocumentMapper documentMapper;
    @Mock
    private IDocumentAccessLogService documentAccessLogService;
    @Mock
    private ProjectActivityMapper projectActivityMapper;
    @Mock
    private ProjectMapper projectMapper;
    @Mock
    private IProjectService projectService;
    @Mock
    private IUserService userService;

    @InjectMocks
    private WorkspaceController workspaceController;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(workspaceController)
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    // ========== my-change-requests tests ==========

    @Test
    @DisplayName("GET /api/workspace/my-change-requests - returns created change requests")
    void myChangeRequests_returnsCreatedRequests() throws Exception {
        ChangeRequest cr = buildChangeRequest(1L, "CR-001", "DRAFT", 10L, CURRENT_USER_ID);

        try (MockedStatic<SecurityUtils> securityUtils = mockStatic(SecurityUtils.class)) {
            securityUtils.when(SecurityUtils::getCurrentUserId).thenReturn(Optional.of(CURRENT_USER_ID));

            when(changeRequestMapper.selectList(any())).thenReturn(List.of(cr));
            when(projectMapper.findByOwnerId(CURRENT_USER_ID)).thenReturn(List.of());
            when(projectService.listByIds(List.of(10L))).thenReturn(List.of(buildProject(10L, "Project A")));

            mockMvc.perform(get("/api/workspace/my-change-requests"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value(200))
                    .andExpect(jsonPath("$.data.list").isArray())
                    .andExpect(jsonPath("$.data.list.length()").value(1))
                    .andExpect(jsonPath("$.data.list[0].id").value(1))
                    .andExpect(jsonPath("$.data.list[0].title").value("CR-001"))
                    .andExpect(jsonPath("$.data.list[0].status").value("DRAFT"))
                    .andExpect(jsonPath("$.data.list[0].projectName").value("Project A"))
                    .andExpect(jsonPath("$.data.list[0].relation").value("CREATED"));
        }
    }

    @Test
    @DisplayName("GET /api/workspace/my-change-requests - includes pending approval requests for owned projects")
    void myChangeRequests_includesPendingApprovalRequests() throws Exception {
        ChangeRequest created = buildChangeRequest(1L, "CR-Created", "DRAFT", 10L, CURRENT_USER_ID);
        ChangeRequest pendingApproval = buildChangeRequest(2L, "CR-Pending", "UNDER_REVIEW", 10L, 50L);

        Project ownedProject = buildProject(10L, "My Project");

        try (MockedStatic<SecurityUtils> securityUtils = mockStatic(SecurityUtils.class)) {
            securityUtils.when(SecurityUtils::getCurrentUserId).thenReturn(Optional.of(CURRENT_USER_ID));

            when(changeRequestMapper.selectList(any()))
                    .thenReturn(List.of(created))
                    .thenReturn(List.of(pendingApproval));
            when(projectMapper.findByOwnerId(CURRENT_USER_ID)).thenReturn(List.of(ownedProject));
            when(projectService.listByIds(List.of(10L))).thenReturn(List.of(ownedProject));

            mockMvc.perform(get("/api/workspace/my-change-requests"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value(200))
                    .andExpect(jsonPath("$.data.list.length()").value(2))
                    .andExpect(jsonPath("$.data.total").value(2));
        }
    }

    @Test
    @DisplayName("GET /api/workspace/my-change-requests - supports pagination")
    void myChangeRequests_supportsPagination() throws Exception {
        ChangeRequest cr = buildChangeRequest(1L, "CR-001", "DRAFT", 10L, CURRENT_USER_ID);

        try (MockedStatic<SecurityUtils> securityUtils = mockStatic(SecurityUtils.class)) {
            securityUtils.when(SecurityUtils::getCurrentUserId).thenReturn(Optional.of(CURRENT_USER_ID));

            when(changeRequestMapper.selectList(any())).thenReturn(List.of(cr));
            when(projectMapper.findByOwnerId(CURRENT_USER_ID)).thenReturn(List.of());
            when(projectService.listByIds(List.of(10L))).thenReturn(List.of(buildProject(10L, "P")));

            mockMvc.perform(get("/api/workspace/my-change-requests")
                            .param("page", "1")
                            .param("pageSize", "10"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.data.page").value(1))
                    .andExpect(jsonPath("$.data.pageSize").value(10));
        }
    }

    @Test
    @DisplayName("GET /api/workspace/my-change-requests - returns error when not authenticated")
    void myChangeRequests_returnsErrorWhenNotAuthenticated() throws Exception {
        try (MockedStatic<SecurityUtils> securityUtils = mockStatic(SecurityUtils.class)) {
            securityUtils.when(SecurityUtils::getCurrentUserId).thenReturn(Optional.empty());

            // BusinessException is thrown and handled by GlobalExceptionHandler
            // Result depends on handler mapping: either 200 with error body or 401 directly
            mockMvc.perform(get("/api/workspace/my-change-requests"))
                    .andExpect(result -> {
                        int httpStatus = result.getResponse().getStatus();
                        String body = result.getResponse().getContentAsString();
                        boolean isExpected = httpStatus == 401 ||
                                (httpStatus == 200 && body.contains("401"));
                        assert isExpected : "Expected 401 but got status=" + httpStatus + " body=" + body;
                    });
        }
    }

    @Test
    @DisplayName("GET /api/workspace/my-change-requests - returns empty when no requests found")
    void myChangeRequests_returnsEmptyWhenNoneFound() throws Exception {
        try (MockedStatic<SecurityUtils> securityUtils = mockStatic(SecurityUtils.class)) {
            securityUtils.when(SecurityUtils::getCurrentUserId).thenReturn(Optional.of(CURRENT_USER_ID));

            when(changeRequestMapper.selectList(any())).thenReturn(List.of());
            when(projectMapper.findByOwnerId(CURRENT_USER_ID)).thenReturn(List.of());

            mockMvc.perform(get("/api/workspace/my-change-requests"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value(200))
                    .andExpect(jsonPath("$.data.list").isEmpty())
                    .andExpect(jsonPath("$.data.total").value(0));
        }
    }

    // ========== subscription-feed tests ==========

    @Test
    @DisplayName("GET /api/workspace/subscription-feed - returns activities for member projects")
    void subscriptionFeed_returnsActivitiesForMemberProjects() throws Exception {
        Project memberProject = buildProject(10L, "Subscribed Project");
        ProjectActivity activity = buildActivity(1L, 10L, CURRENT_USER_ID, "TASK_CREATED", "Created a new task");

        try (MockedStatic<SecurityUtils> securityUtils = mockStatic(SecurityUtils.class)) {
            securityUtils.when(SecurityUtils::getCurrentUserId).thenReturn(Optional.of(CURRENT_USER_ID));

            when(projectMapper.findByMemberId(CURRENT_USER_ID)).thenReturn(List.of(memberProject));
            when(projectActivityMapper.selectList(any())).thenReturn(List.of(activity));
            when(projectService.listByIds(List.of(10L))).thenReturn(List.of(memberProject));

            User actor = new User();
            actor.setId(CURRENT_USER_ID);
            actor.setRealName("Test User");
            when(userService.getByIds(List.of(CURRENT_USER_ID))).thenReturn(Map.of(CURRENT_USER_ID, actor));

            mockMvc.perform(get("/api/workspace/subscription-feed"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value(200))
                    .andExpect(jsonPath("$.data").isArray())
                    .andExpect(jsonPath("$.data.length()").value(1))
                    .andExpect(jsonPath("$.data[0].activityType").value("TASK_CREATED"))
                    .andExpect(jsonPath("$.data[0].targetName").value("Subscribed Project"))
                    .andExpect(jsonPath("$.data[0].actorName").value("Test User"));
        }
    }

    @Test
    @DisplayName("GET /api/workspace/subscription-feed - returns empty when user has no projects")
    void subscriptionFeed_returnsEmptyWhenNoProjects() throws Exception {
        try (MockedStatic<SecurityUtils> securityUtils = mockStatic(SecurityUtils.class)) {
            securityUtils.when(SecurityUtils::getCurrentUserId).thenReturn(Optional.of(CURRENT_USER_ID));

            when(projectMapper.findByMemberId(CURRENT_USER_ID)).thenReturn(List.of());

            mockMvc.perform(get("/api/workspace/subscription-feed"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value(200))
                    .andExpect(jsonPath("$.data").isEmpty());
        }
    }

    @Test
    @DisplayName("GET /api/workspace/subscription-feed - returns error when not authenticated")
    void subscriptionFeed_returnsErrorWhenNotAuthenticated() throws Exception {
        try (MockedStatic<SecurityUtils> securityUtils = mockStatic(SecurityUtils.class)) {
            securityUtils.when(SecurityUtils::getCurrentUserId).thenReturn(Optional.empty());

            mockMvc.perform(get("/api/workspace/subscription-feed"))
                    .andExpect(result -> {
                        int httpStatus = result.getResponse().getStatus();
                        String body = result.getResponse().getContentAsString();
                        boolean isExpected = httpStatus == 401 ||
                                (httpStatus == 200 && body.contains("401"));
                        assert isExpected : "Expected 401 but got status=" + httpStatus + " body=" + body;
                    });
        }
    }

    @Test
    @DisplayName("GET /api/workspace/subscription-feed - returns empty list when no activities exist")
    void subscriptionFeed_returnsEmptyWhenNoActivities() throws Exception {
        Project memberProject = buildProject(10L, "Project");

        try (MockedStatic<SecurityUtils> securityUtils = mockStatic(SecurityUtils.class)) {
            securityUtils.when(SecurityUtils::getCurrentUserId).thenReturn(Optional.of(CURRENT_USER_ID));

            when(projectMapper.findByMemberId(CURRENT_USER_ID)).thenReturn(List.of(memberProject));
            when(projectActivityMapper.selectList(any())).thenReturn(List.of());

            mockMvc.perform(get("/api/workspace/subscription-feed"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value(200))
                    .andExpect(jsonPath("$.data").isEmpty());
        }
    }

    // ========== helper methods ==========

    private ChangeRequest buildChangeRequest(Long id, String title, String status, Long projectId, Long creatorId) {
        ChangeRequest cr = new ChangeRequest();
        cr.setId(id);
        cr.setTitle(title);
        cr.setStatus(status);
        cr.setProjectId(projectId);
        cr.setCreatorId(creatorId);
        cr.setDeleted(false);
        cr.setCreateTime(LocalDateTime.of(2025, 10, 1, 10, 0));
        cr.setUpdateTime(LocalDateTime.of(2025, 10, 2, 10, 0));
        return cr;
    }

    private Project buildProject(Long id, String name) {
        Project p = new Project();
        p.setId(id);
        p.setName(name);
        return p;
    }

    private ProjectActivity buildActivity(Long id, Long projectId, Long userId, String type, String content) {
        ProjectActivity a = new ProjectActivity();
        a.setId(id);
        a.setProjectId(projectId);
        a.setUserId(userId);
        a.setActivityType(type);
        a.setContent(content);
        a.setCreateTime(LocalDateTime.of(2025, 10, 1, 12, 0));
        return a;
    }
}
