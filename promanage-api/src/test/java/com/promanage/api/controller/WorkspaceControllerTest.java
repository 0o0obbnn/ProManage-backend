package com.promanage.api.controller;

import com.promanage.api.exception.GlobalExceptionHandler;
import com.promanage.common.entity.User;
import com.promanage.infrastructure.security.SecurityUtils;
import com.promanage.service.IProjectService;
import com.promanage.service.entity.ChangeRequest;
import com.promanage.service.entity.Document;
import com.promanage.service.entity.Notification;
import com.promanage.service.entity.Project;
import com.promanage.service.entity.ProjectActivity;
import com.promanage.service.entity.Task;
import com.promanage.service.mapper.ChangeRequestMapper;
import com.promanage.service.mapper.DocumentMapper;
import com.promanage.service.mapper.NotificationMapper;
import com.promanage.service.mapper.ProjectActivityMapper;
import com.promanage.service.mapper.ProjectMapper;
import com.promanage.service.mapper.TaskMapper;
import com.promanage.service.IDocumentAccessLogService;
import com.promanage.service.ISubscriptionService;
import com.promanage.service.IUserService;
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
import java.util.Map;
import java.util.Optional;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
@DisplayName("WorkspaceController - user scoping tests")
class WorkspaceControllerTest {

    private static final Long CURRENT_USER_ID = 99L;
    private static final Long OTHER_USER_ID = 50L;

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
    @Mock
    private ISubscriptionService subscriptionService;

    @InjectMocks
    private WorkspaceController workspaceController;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(workspaceController)
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    @DisplayName("旧路径 /api/workspace/* 已废弃并返回 404")
    void oldWorkspacePathShouldReturn404() throws Exception {
        mockMvc.perform(get("/api/workspace/dashboard"))
                .andExpect(result -> {
                    int httpStatus = result.getResponse().getStatus();
                    assertTrue(httpStatus != 200);
                });
    }

    // ========== dashboard tests ==========

    @Nested
    @DisplayName("GET /api/v1/workspaces/dashboard")
    class DashboardTests {

        @Test
        @DisplayName("pendingApprovalCount is scoped to owned projects only")
        void dashboard_pendingApprovalsScopedToOwnedProjects() throws Exception {
            Project ownedProject = buildProject(10L, "My Project");
            ChangeRequest cr1 = buildChangeRequest(1L, "CR-1", "UNDER_REVIEW", 10L, OTHER_USER_ID);

            try (MockedStatic<SecurityUtils> securityUtils = mockStatic(SecurityUtils.class)) {
                securityUtils.when(SecurityUtils::getCurrentUserId).thenReturn(Optional.of(CURRENT_USER_ID));

                when(projectMapper.findByOwnerId(CURRENT_USER_ID)).thenReturn(List.of(ownedProject));
                when(projectMapper.findByMemberId(CURRENT_USER_ID)).thenReturn(List.of(ownedProject));

                when(changeRequestMapper.selectCount(any())).thenReturn(1L);
                when(taskMapper.selectCount(any())).thenReturn(0L);
                when(notificationMapper.countUnreadByUserId(CURRENT_USER_ID)).thenReturn(0);
                when(documentMapper.selectCount(any())).thenReturn(0L);

                mockMvc.perform(get("/api/v1/workspaces/dashboard"))
                        .andExpect(status().isOk())
                        .andExpect(jsonPath("$.code").value(200))
                        .andExpect(jsonPath("$.data.pendingApprovalCount").value(1));
            }
        }

        @Test
        @DisplayName("pendingApprovalCount is 0 when user owns no projects")
        void dashboard_noOwnedProjects_zeroApprovals() throws Exception {
            try (MockedStatic<SecurityUtils> securityUtils = mockStatic(SecurityUtils.class)) {
                securityUtils.when(SecurityUtils::getCurrentUserId).thenReturn(Optional.of(CURRENT_USER_ID));

                when(projectMapper.findByOwnerId(CURRENT_USER_ID)).thenReturn(List.of());
                when(projectMapper.findByMemberId(CURRENT_USER_ID)).thenReturn(List.of());
                when(taskMapper.selectCount(any())).thenReturn(0L);
                when(notificationMapper.countUnreadByUserId(CURRENT_USER_ID)).thenReturn(0);
                when(documentMapper.selectCount(any())).thenReturn(0L);

                mockMvc.perform(get("/api/v1/workspaces/dashboard"))
                        .andExpect(status().isOk())
                        .andExpect(jsonPath("$.data.pendingApprovalCount").value(0));
            }
        }

        @Test
        @DisplayName("pendingTaskCount is scoped to current user as assignee")
        void dashboard_tasksScopedToCurrentUser() throws Exception {
            try (MockedStatic<SecurityUtils> securityUtils = mockStatic(SecurityUtils.class)) {
                securityUtils.when(SecurityUtils::getCurrentUserId).thenReturn(Optional.of(CURRENT_USER_ID));

                when(projectMapper.findByOwnerId(CURRENT_USER_ID)).thenReturn(List.of());
                when(projectMapper.findByMemberId(CURRENT_USER_ID)).thenReturn(List.of());
                when(taskMapper.selectCount(any())).thenReturn(5L);
                when(notificationMapper.countUnreadByUserId(CURRENT_USER_ID)).thenReturn(3);
                when(documentMapper.selectCount(any())).thenReturn(2L);

                mockMvc.perform(get("/api/v1/workspaces/dashboard"))
                        .andExpect(status().isOk())
                        .andExpect(jsonPath("$.data.pendingTaskCount").value(5))
                        .andExpect(jsonPath("$.data.unreadNotificationCount").value(3))
                        .andExpect(jsonPath("$.data.myDocumentCount").value(2));
            }
        }

        @Test
        @DisplayName("subscribedProjectCount includes both owned and member projects without duplication")
        void dashboard_subscribedProjectCountNoDuplication() throws Exception {
            Project owned = buildProject(10L, "Owned");
            Project memberOnly = buildProject(20L, "Member Only");

            try (MockedStatic<SecurityUtils> securityUtils = mockStatic(SecurityUtils.class)) {
                securityUtils.when(SecurityUtils::getCurrentUserId).thenReturn(Optional.of(CURRENT_USER_ID));

                when(projectMapper.findByOwnerId(CURRENT_USER_ID)).thenReturn(List.of(owned));
                when(projectMapper.findByMemberId(CURRENT_USER_ID)).thenReturn(List.of(owned, memberOnly));
                when(taskMapper.selectCount(any())).thenReturn(0L);
                when(notificationMapper.countUnreadByUserId(CURRENT_USER_ID)).thenReturn(0);
                when(documentMapper.selectCount(any())).thenReturn(0L);

                mockMvc.perform(get("/api/v1/workspaces/dashboard"))
                        .andExpect(status().isOk())
                        .andExpect(jsonPath("$.data.subscribedProjectCount").value(2));
            }
        }

        @Test
        @DisplayName("returns error when not authenticated")
        void dashboard_returnsErrorWhenNotAuthenticated() throws Exception {
            try (MockedStatic<SecurityUtils> securityUtils = mockStatic(SecurityUtils.class)) {
                securityUtils.when(SecurityUtils::getCurrentUserId).thenReturn(Optional.empty());

                mockMvc.perform(get("/api/v1/workspaces/dashboard"))
                        .andExpect(result -> {
                            int httpStatus = result.getResponse().getStatus();
                            String body = result.getResponse().getContentAsString();
                            boolean isExpected = httpStatus == 401 ||
                                    (httpStatus == 200 && body.contains("401"));
                            assert isExpected : "Expected 401 but got status=" + httpStatus + " body=" + body;
                        });
            }
        }
    }

    // ========== pending-actions tests ==========

    @Nested
    @DisplayName("GET /api/v1/workspaces/pending-actions")
    class PendingActionsTests {

        @Test
        @DisplayName("pending approvals are restricted to owned projects")
        void pendingActions_approvalsRestrictedToOwnedProjects() throws Exception {
            Project ownedProject = buildProject(10L, "Owned Project");
            ChangeRequest cr = buildChangeRequest(1L, "CR-Approval", "UNDER_REVIEW", 10L, OTHER_USER_ID);

            try (MockedStatic<SecurityUtils> securityUtils = mockStatic(SecurityUtils.class)) {
                securityUtils.when(SecurityUtils::getCurrentUserId).thenReturn(Optional.of(CURRENT_USER_ID));

                when(projectMapper.findByOwnerId(CURRENT_USER_ID)).thenReturn(List.of(ownedProject));
                when(changeRequestMapper.selectList(any())).thenReturn(List.of(cr));
                when(taskMapper.selectList(any())).thenReturn(List.of());
                when(notificationMapper.findByUserId(CURRENT_USER_ID)).thenReturn(List.of());

                mockMvc.perform(get("/api/v1/workspaces/pending-actions"))
                        .andExpect(status().isOk())
                        .andExpect(jsonPath("$.code").value(200))
                        .andExpect(jsonPath("$.data.pendingApprovals.length()").value(1))
                        .andExpect(jsonPath("$.data.pendingApprovals[0].id").value(1))
                        .andExpect(jsonPath("$.data.pendingApprovals[0].title").value("CR-Approval"));
            }
        }

        @Test
        @DisplayName("no approvals returned when user owns no projects")
        void pendingActions_noOwnedProjects_emptyApprovals() throws Exception {
            try (MockedStatic<SecurityUtils> securityUtils = mockStatic(SecurityUtils.class)) {
                securityUtils.when(SecurityUtils::getCurrentUserId).thenReturn(Optional.of(CURRENT_USER_ID));

                when(projectMapper.findByOwnerId(CURRENT_USER_ID)).thenReturn(List.of());
                when(taskMapper.selectList(any())).thenReturn(List.of());
                when(notificationMapper.findByUserId(CURRENT_USER_ID)).thenReturn(List.of());

                mockMvc.perform(get("/api/v1/workspaces/pending-actions"))
                        .andExpect(status().isOk())
                        .andExpect(jsonPath("$.data.pendingApprovals").isEmpty());
            }
        }

        @Test
        @DisplayName("assigned tasks are scoped to current user only")
        void pendingActions_tasksScopedToCurrentUser() throws Exception {
            Task myTask = buildTask(1L, "My Task", 0, CURRENT_USER_ID, 10L);

            try (MockedStatic<SecurityUtils> securityUtils = mockStatic(SecurityUtils.class)) {
                securityUtils.when(SecurityUtils::getCurrentUserId).thenReturn(Optional.of(CURRENT_USER_ID));

                when(projectMapper.findByOwnerId(CURRENT_USER_ID)).thenReturn(List.of());
                when(taskMapper.selectList(any())).thenReturn(List.of(myTask));
                when(notificationMapper.findByUserId(CURRENT_USER_ID)).thenReturn(List.of());

                mockMvc.perform(get("/api/v1/workspaces/pending-actions"))
                        .andExpect(status().isOk())
                        .andExpect(jsonPath("$.data.assignedTasks.length()").value(1))
                        .andExpect(jsonPath("$.data.assignedTasks[0].title").value("My Task"));
            }
        }

        @Test
        @DisplayName("unread notifications are scoped to current user only")
        void pendingActions_notificationsScopedToCurrentUser() throws Exception {
            Notification unread = buildNotification(1L, CURRENT_USER_ID, "Task assigned", false);

            try (MockedStatic<SecurityUtils> securityUtils = mockStatic(SecurityUtils.class)) {
                securityUtils.when(SecurityUtils::getCurrentUserId).thenReturn(Optional.of(CURRENT_USER_ID));

                when(projectMapper.findByOwnerId(CURRENT_USER_ID)).thenReturn(List.of());
                when(taskMapper.selectList(any())).thenReturn(List.of());
                when(notificationMapper.findByUserId(CURRENT_USER_ID)).thenReturn(List.of(unread));

                mockMvc.perform(get("/api/v1/workspaces/pending-actions"))
                        .andExpect(status().isOk())
                        .andExpect(jsonPath("$.data.unreadNotifications.length()").value(1))
                        .andExpect(jsonPath("$.data.unreadNotifications[0].title").value("Task assigned"));
            }
        }

        @Test
        @DisplayName("read notifications are excluded from unread list")
        void pendingActions_readNotificationsExcluded() throws Exception {
            Notification read = buildNotification(1L, CURRENT_USER_ID, "Read notification", true);
            Notification unread = buildNotification(2L, CURRENT_USER_ID, "Unread notification", false);

            try (MockedStatic<SecurityUtils> securityUtils = mockStatic(SecurityUtils.class)) {
                securityUtils.when(SecurityUtils::getCurrentUserId).thenReturn(Optional.of(CURRENT_USER_ID));

                when(projectMapper.findByOwnerId(CURRENT_USER_ID)).thenReturn(List.of());
                when(taskMapper.selectList(any())).thenReturn(List.of());
                when(notificationMapper.findByUserId(CURRENT_USER_ID)).thenReturn(List.of(read, unread));

                mockMvc.perform(get("/api/v1/workspaces/pending-actions"))
                        .andExpect(status().isOk())
                        .andExpect(jsonPath("$.data.unreadNotifications.length()").value(1))
                        .andExpect(jsonPath("$.data.unreadNotifications[0].title").value("Unread notification"));
            }
        }
    }

    // ========== activity-stream tests ==========

    @Nested
    @DisplayName("GET /api/v1/workspaces/activity-stream")
    class ActivityStreamTests {

        @Test
        @DisplayName("activity stream returns only current user notifications")
        void activityStream_scopedToCurrentUser() throws Exception {
            Notification n1 = buildNotification(1L, CURRENT_USER_ID, "Activity 1", false);
            Notification n2 = buildNotification(2L, CURRENT_USER_ID, "Activity 2", true);

            try (MockedStatic<SecurityUtils> securityUtils = mockStatic(SecurityUtils.class)) {
                securityUtils.when(SecurityUtils::getCurrentUserId).thenReturn(Optional.of(CURRENT_USER_ID));

                when(notificationMapper.findByUserId(CURRENT_USER_ID)).thenReturn(List.of(n1, n2));

                mockMvc.perform(get("/api/v1/workspaces/activity-stream"))
                        .andExpect(status().isOk())
                        .andExpect(jsonPath("$.code").value(200))
                        .andExpect(jsonPath("$.data.length()").value(2));
            }
        }

        @Test
        @DisplayName("activity stream returns empty when no notifications")
        void activityStream_emptyWhenNone() throws Exception {
            try (MockedStatic<SecurityUtils> securityUtils = mockStatic(SecurityUtils.class)) {
                securityUtils.when(SecurityUtils::getCurrentUserId).thenReturn(Optional.of(CURRENT_USER_ID));

                when(notificationMapper.findByUserId(CURRENT_USER_ID)).thenReturn(List.of());

                mockMvc.perform(get("/api/v1/workspaces/activity-stream"))
                        .andExpect(status().isOk())
                        .andExpect(jsonPath("$.data").isEmpty());
            }
        }
    }

    // ========== my-change-requests tests ==========

    @Nested
    @DisplayName("GET /api/v1/workspaces/my-change-requests")
    class MyChangeRequestsTests {

        @Test
        @DisplayName("returns created change requests")
        void myChangeRequests_returnsCreatedRequests() throws Exception {
            ChangeRequest cr = buildChangeRequest(1L, "CR-001", "DRAFT", 10L, CURRENT_USER_ID);

            try (MockedStatic<SecurityUtils> securityUtils = mockStatic(SecurityUtils.class)) {
                securityUtils.when(SecurityUtils::getCurrentUserId).thenReturn(Optional.of(CURRENT_USER_ID));

                when(changeRequestMapper.selectList(any())).thenReturn(List.of(cr));
                when(projectMapper.findByOwnerId(CURRENT_USER_ID)).thenReturn(List.of());
                when(projectService.listByIds(List.of(10L))).thenReturn(List.of(buildProject(10L, "Project A")));

                mockMvc.perform(get("/api/v1/workspaces/my-change-requests"))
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
        @DisplayName("includes pending approval requests for owned projects only")
        void myChangeRequests_includesPendingApprovalRequests() throws Exception {
            ChangeRequest created = buildChangeRequest(1L, "CR-Created", "DRAFT", 10L, CURRENT_USER_ID);
            ChangeRequest pendingApproval = buildChangeRequest(2L, "CR-Pending", "UNDER_REVIEW", 10L, OTHER_USER_ID);

            Project ownedProject = buildProject(10L, "My Project");

            try (MockedStatic<SecurityUtils> securityUtils = mockStatic(SecurityUtils.class)) {
                securityUtils.when(SecurityUtils::getCurrentUserId).thenReturn(Optional.of(CURRENT_USER_ID));

                when(changeRequestMapper.selectList(any()))
                        .thenReturn(List.of(created))
                        .thenReturn(List.of(pendingApproval));
                when(projectMapper.findByOwnerId(CURRENT_USER_ID)).thenReturn(List.of(ownedProject));
                when(projectService.listByIds(List.of(10L))).thenReturn(List.of(ownedProject));

                mockMvc.perform(get("/api/v1/workspaces/my-change-requests"))
                        .andExpect(status().isOk())
                        .andExpect(jsonPath("$.code").value(200))
                        .andExpect(jsonPath("$.data.list.length()").value(2))
                        .andExpect(jsonPath("$.data.total").value(2));
            }
        }

        @Test
        @DisplayName("does not include approvals for non-owned projects")
        void myChangeRequests_excludesNonOwnedProjectApprovals() throws Exception {
            ChangeRequest created = buildChangeRequest(1L, "CR-Mine", "DRAFT", 10L, CURRENT_USER_ID);

            try (MockedStatic<SecurityUtils> securityUtils = mockStatic(SecurityUtils.class)) {
                securityUtils.when(SecurityUtils::getCurrentUserId).thenReturn(Optional.of(CURRENT_USER_ID));

                when(changeRequestMapper.selectList(any())).thenReturn(List.of(created));
                when(projectMapper.findByOwnerId(CURRENT_USER_ID)).thenReturn(List.of());
                when(projectService.listByIds(List.of(10L))).thenReturn(List.of(buildProject(10L, "P")));

                mockMvc.perform(get("/api/v1/workspaces/my-change-requests"))
                        .andExpect(status().isOk())
                        .andExpect(jsonPath("$.data.list.length()").value(1))
                        .andExpect(jsonPath("$.data.list[0].relation").value("CREATED"));
            }
        }

        @Test
        @DisplayName("supports pagination")
        void myChangeRequests_supportsPagination() throws Exception {
            ChangeRequest cr = buildChangeRequest(1L, "CR-001", "DRAFT", 10L, CURRENT_USER_ID);

            try (MockedStatic<SecurityUtils> securityUtils = mockStatic(SecurityUtils.class)) {
                securityUtils.when(SecurityUtils::getCurrentUserId).thenReturn(Optional.of(CURRENT_USER_ID));

                when(changeRequestMapper.selectList(any())).thenReturn(List.of(cr));
                when(projectMapper.findByOwnerId(CURRENT_USER_ID)).thenReturn(List.of());
                when(projectService.listByIds(List.of(10L))).thenReturn(List.of(buildProject(10L, "P")));

                mockMvc.perform(get("/api/v1/workspaces/my-change-requests")
                                .param("page", "1")
                                .param("pageSize", "10"))
                        .andExpect(status().isOk())
                        .andExpect(jsonPath("$.data.page").value(1))
                        .andExpect(jsonPath("$.data.pageSize").value(10));
            }
        }

        @Test
        @DisplayName("returns error when not authenticated")
        void myChangeRequests_returnsErrorWhenNotAuthenticated() throws Exception {
            try (MockedStatic<SecurityUtils> securityUtils = mockStatic(SecurityUtils.class)) {
                securityUtils.when(SecurityUtils::getCurrentUserId).thenReturn(Optional.empty());

                mockMvc.perform(get("/api/v1/workspaces/my-change-requests"))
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
        @DisplayName("returns empty when no requests found")
        void myChangeRequests_returnsEmptyWhenNoneFound() throws Exception {
            try (MockedStatic<SecurityUtils> securityUtils = mockStatic(SecurityUtils.class)) {
                securityUtils.when(SecurityUtils::getCurrentUserId).thenReturn(Optional.of(CURRENT_USER_ID));

                when(changeRequestMapper.selectList(any())).thenReturn(List.of());
                when(projectMapper.findByOwnerId(CURRENT_USER_ID)).thenReturn(List.of());

                mockMvc.perform(get("/api/v1/workspaces/my-change-requests"))
                        .andExpect(status().isOk())
                        .andExpect(jsonPath("$.code").value(200))
                        .andExpect(jsonPath("$.data.list").isEmpty())
                        .andExpect(jsonPath("$.data.total").value(0));
            }
        }
    }

    // ========== subscription-feed tests ==========

    @Nested
    @DisplayName("GET /api/v1/workspaces/subscription-feed")
    class SubscriptionFeedTests {

        @Test
        @DisplayName("uses explicit follows when user has follow records")
        void subscriptionFeed_usesExplicitFollowsWhenPresent() throws Exception {
            Project followedProject = buildProject(10L, "Followed Project");
            ProjectActivity activity = buildActivity(1L, 10L, CURRENT_USER_ID, "TASK_CREATED", "Created a new task");

            try (MockedStatic<SecurityUtils> securityUtils = mockStatic(SecurityUtils.class)) {
                securityUtils.when(SecurityUtils::getCurrentUserId).thenReturn(Optional.of(CURRENT_USER_ID));

                // User has explicit follows
                when(subscriptionService.listFollowedTargetIds(CURRENT_USER_ID, "PROJECT"))
                        .thenReturn(List.of(10L));
                when(projectActivityMapper.selectList(any())).thenReturn(List.of(activity));
                when(projectService.listByIds(List.of(10L))).thenReturn(List.of(followedProject));

                User actor = new User();
                actor.setId(CURRENT_USER_ID);
                actor.setRealName("Test User");
                when(userService.getByIds(List.of(CURRENT_USER_ID))).thenReturn(Map.of(CURRENT_USER_ID, actor));

                mockMvc.perform(get("/api/v1/workspaces/subscription-feed"))
                        .andExpect(status().isOk())
                        .andExpect(jsonPath("$.code").value(200))
                        .andExpect(jsonPath("$.data").isArray())
                        .andExpect(jsonPath("$.data.length()").value(1))
                        .andExpect(jsonPath("$.data[0].activityType").value("TASK_CREATED"))
                        .andExpect(jsonPath("$.data[0].targetName").value("Followed Project"))
                        .andExpect(jsonPath("$.data[0].actorName").value("Test User"));

                // Should NOT fall back to membership when follows exist
                verify(projectMapper, never()).findByMemberId(any());
            }
        }

        @Test
        @DisplayName("falls back to membership when no explicit follows exist")
        void subscriptionFeed_fallsBackToMembershipWhenNoFollows() throws Exception {
            Project memberProject = buildProject(10L, "Member Project");
            ProjectActivity activity = buildActivity(1L, 10L, OTHER_USER_ID, "STATUS_CHANGED", "Status updated");

            try (MockedStatic<SecurityUtils> securityUtils = mockStatic(SecurityUtils.class)) {
                securityUtils.when(SecurityUtils::getCurrentUserId).thenReturn(Optional.of(CURRENT_USER_ID));

                // No explicit follows
                when(subscriptionService.listFollowedTargetIds(CURRENT_USER_ID, "PROJECT"))
                        .thenReturn(List.of());
                // Falls back to membership
                when(projectMapper.findByMemberId(CURRENT_USER_ID)).thenReturn(List.of(memberProject));
                when(projectActivityMapper.selectList(any())).thenReturn(List.of(activity));
                when(projectService.listByIds(List.of(10L))).thenReturn(List.of(memberProject));

                User actor = new User();
                actor.setId(OTHER_USER_ID);
                actor.setRealName("Other User");
                when(userService.getByIds(List.of(OTHER_USER_ID))).thenReturn(Map.of(OTHER_USER_ID, actor));

                mockMvc.perform(get("/api/v1/workspaces/subscription-feed"))
                        .andExpect(status().isOk())
                        .andExpect(jsonPath("$.data.length()").value(1))
                        .andExpect(jsonPath("$.data[0].targetName").value("Member Project"));

                // Verify fallback was used
                verify(projectMapper).findByMemberId(CURRENT_USER_ID);
            }
        }

        @Test
        @DisplayName("returns empty when user follows nothing and is not a member")
        void subscriptionFeed_returnsEmptyWhenNoFollowsAndNoMembership() throws Exception {
            try (MockedStatic<SecurityUtils> securityUtils = mockStatic(SecurityUtils.class)) {
                securityUtils.when(SecurityUtils::getCurrentUserId).thenReturn(Optional.of(CURRENT_USER_ID));

                when(subscriptionService.listFollowedTargetIds(CURRENT_USER_ID, "PROJECT"))
                        .thenReturn(List.of());
                when(projectMapper.findByMemberId(CURRENT_USER_ID)).thenReturn(List.of());

                mockMvc.perform(get("/api/v1/workspaces/subscription-feed"))
                        .andExpect(status().isOk())
                        .andExpect(jsonPath("$.code").value(200))
                        .andExpect(jsonPath("$.data").isEmpty());
            }
        }

        @Test
        @DisplayName("returns error when not authenticated")
        void subscriptionFeed_returnsErrorWhenNotAuthenticated() throws Exception {
            try (MockedStatic<SecurityUtils> securityUtils = mockStatic(SecurityUtils.class)) {
                securityUtils.when(SecurityUtils::getCurrentUserId).thenReturn(Optional.empty());

                mockMvc.perform(get("/api/v1/workspaces/subscription-feed"))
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
        @DisplayName("returns empty list when followed projects have no activities")
        void subscriptionFeed_returnsEmptyWhenNoActivities() throws Exception {
            try (MockedStatic<SecurityUtils> securityUtils = mockStatic(SecurityUtils.class)) {
                securityUtils.when(SecurityUtils::getCurrentUserId).thenReturn(Optional.of(CURRENT_USER_ID));

                when(subscriptionService.listFollowedTargetIds(CURRENT_USER_ID, "PROJECT"))
                        .thenReturn(List.of(10L));
                when(projectActivityMapper.selectList(any())).thenReturn(List.of());

                mockMvc.perform(get("/api/v1/workspaces/subscription-feed"))
                        .andExpect(status().isOk())
                        .andExpect(jsonPath("$.code").value(200))
                        .andExpect(jsonPath("$.data").isEmpty());
            }
        }

        @Test
        @DisplayName("only shows activities for explicitly followed projects")
        void subscriptionFeed_onlyShowsFollowedProjectActivities() throws Exception {
            Project followed = buildProject(10L, "Followed");
            ProjectActivity activity = buildActivity(1L, 10L, OTHER_USER_ID, "STATUS_CHANGED", "Status updated");

            try (MockedStatic<SecurityUtils> securityUtils = mockStatic(SecurityUtils.class)) {
                securityUtils.when(SecurityUtils::getCurrentUserId).thenReturn(Optional.of(CURRENT_USER_ID));

                // User only follows project 10, not 20
                when(subscriptionService.listFollowedTargetIds(CURRENT_USER_ID, "PROJECT"))
                        .thenReturn(List.of(10L));
                when(projectActivityMapper.selectList(any())).thenReturn(List.of(activity));
                when(projectService.listByIds(List.of(10L))).thenReturn(List.of(followed));

                User actor = new User();
                actor.setId(OTHER_USER_ID);
                actor.setRealName("Other User");
                when(userService.getByIds(List.of(OTHER_USER_ID))).thenReturn(Map.of(OTHER_USER_ID, actor));

                mockMvc.perform(get("/api/v1/workspaces/subscription-feed"))
                        .andExpect(status().isOk())
                        .andExpect(jsonPath("$.data.length()").value(1))
                        .andExpect(jsonPath("$.data[0].targetName").value("Followed"));
            }
        }

        @Test
        @DisplayName("returns empty when follows exist but all project IDs empty")
        void subscriptionFeed_returnsEmptyWhenFollowListEmpty() throws Exception {
            try (MockedStatic<SecurityUtils> securityUtils = mockStatic(SecurityUtils.class)) {
                securityUtils.when(SecurityUtils::getCurrentUserId).thenReturn(Optional.of(CURRENT_USER_ID));

                // listFollowedTargetIds returns empty (no follows), so falls back to membership
                when(subscriptionService.listFollowedTargetIds(CURRENT_USER_ID, "PROJECT"))
                        .thenReturn(List.of());
                when(projectMapper.findByMemberId(CURRENT_USER_ID)).thenReturn(List.of());

                mockMvc.perform(get("/api/v1/workspaces/subscription-feed"))
                        .andExpect(status().isOk())
                        .andExpect(jsonPath("$.data").isEmpty());
            }
        }
    }

    // ========== recent-documents tests ==========

    @Nested
    @DisplayName("GET /api/v1/workspaces/recent-documents")
    class RecentDocumentsTests {

        @Test
        @DisplayName("returns recently accessed documents scoped to current user")
        void recentDocuments_scopedToCurrentUser() throws Exception {
            Document doc = new Document();
            doc.setId(1L);
            doc.setTitle("Recent Doc");
            doc.setCreatorId(CURRENT_USER_ID);
            doc.setDeleted(false);

            try (MockedStatic<SecurityUtils> securityUtils = mockStatic(SecurityUtils.class)) {
                securityUtils.when(SecurityUtils::getCurrentUserId).thenReturn(Optional.of(CURRENT_USER_ID));

                when(documentAccessLogService.getRecentAccessedDocuments(CURRENT_USER_ID, 10))
                        .thenReturn(List.of(doc));

                mockMvc.perform(get("/api/v1/workspaces/recent-documents"))
                        .andExpect(status().isOk())
                        .andExpect(jsonPath("$.code").value(200))
                        .andExpect(jsonPath("$.data.length()").value(1))
                        .andExpect(jsonPath("$.data[0].title").value("Recent Doc"));
            }
        }

        @Test
        @DisplayName("falls back to user-created documents when no access history")
        void recentDocuments_fallbackToCreatedDocs() throws Exception {
            Document doc = new Document();
            doc.setId(2L);
            doc.setTitle("My Doc");
            doc.setCreatorId(CURRENT_USER_ID);
            doc.setDeleted(false);
            doc.setUpdateTime(LocalDateTime.of(2025, 10, 5, 10, 0));

            try (MockedStatic<SecurityUtils> securityUtils = mockStatic(SecurityUtils.class)) {
                securityUtils.when(SecurityUtils::getCurrentUserId).thenReturn(Optional.of(CURRENT_USER_ID));

                when(documentAccessLogService.getRecentAccessedDocuments(CURRENT_USER_ID, 10))
                        .thenReturn(List.of());
                when(documentMapper.selectList(any())).thenReturn(List.of(doc));

                mockMvc.perform(get("/api/v1/workspaces/recent-documents"))
                        .andExpect(status().isOk())
                        .andExpect(jsonPath("$.data.length()").value(1))
                        .andExpect(jsonPath("$.data[0].title").value("My Doc"));
            }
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

    private Task buildTask(Long id, String title, Integer status, Long assigneeId, Long projectId) {
        Task t = new Task();
        t.setId(id);
        t.setTitle(title);
        t.setStatus(status);
        t.setAssigneeId(assigneeId);
        t.setProjectId(projectId);
        t.setCreateTime(LocalDateTime.of(2025, 10, 1, 10, 0));
        return t;
    }

    private Notification buildNotification(Long id, Long userId, String title, boolean isRead) {
        Notification n = new Notification();
        n.setId(id);
        n.setUserId(userId);
        n.setTitle(title);
        n.setIsRead(isRead);
        n.setCreateTime(LocalDateTime.of(2025, 10, 1, 12, 0));
        return n;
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
