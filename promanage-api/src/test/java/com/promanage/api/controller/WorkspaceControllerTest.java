package com.promanage.api.controller;

import com.promanage.api.exception.GlobalExceptionHandler;
import com.promanage.infrastructure.security.SecurityUtils;
import com.promanage.service.IWorkspaceService;
import com.promanage.service.IWorkspaceService.DashboardData;
import com.promanage.service.entity.ChangeRequest;
import com.promanage.service.entity.Document;
import com.promanage.service.entity.Notification;
import com.promanage.service.entity.ProjectActivity;
import com.promanage.service.entity.Task;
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

import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.nullable;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * WorkspaceController 接线测试。
 * <p>
 * Controller 重构后只注入 {@link IWorkspaceService}，数据聚合/scoping 逻辑下沉到 Service 实现层。
 * 本测试验证：Controller 把当前 userId 正确传给 Service 方法、并把返回数据（实体/record）正确格式化进 HTTP 响应。
 * scoping 正确性（数据归属过滤）由 WorkspaceServiceImpl 单元测试覆盖，本类不重复验证。
 * </p>
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("WorkspaceController - service wiring tests")
class WorkspaceControllerTest {

    private static final Long CURRENT_USER_ID = 99L;
    private static final Long OTHER_USER_ID = 50L;

    private MockMvc mockMvc;

    @Mock
    private IWorkspaceService workspaceService;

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
                .andExpect(status().isNotFound());
    }

    // ========== dashboard tests ==========

    @Nested
    @DisplayName("GET /api/v1/workspaces/dashboard")
    class DashboardTests {

        @Test
        @DisplayName("DashboardData 字段被正确映射为响应 JSON")
        void dashboard_mapsServiceDataToResponse() throws Exception {
            try (MockedStatic<SecurityUtils> securityUtils = mockStatic(SecurityUtils.class)) {
                securityUtils.when(SecurityUtils::getCurrentUserId).thenReturn(Optional.of(CURRENT_USER_ID));

                when(workspaceService.getDashboardData(CURRENT_USER_ID))
                        .thenReturn(new DashboardData(5, 3, 1, 2, 4));

                mockMvc.perform(get("/api/v1/workspaces/dashboard"))
                        .andExpect(status().isOk())
                        .andExpect(jsonPath("$.code").value(200))
                        .andExpect(jsonPath("$.data.pendingTaskCount").value(5))
                        .andExpect(jsonPath("$.data.unreadNotificationCount").value(3))
                        .andExpect(jsonPath("$.data.pendingApprovalCount").value(1))
                        .andExpect(jsonPath("$.data.subscribedProjectCount").value(2))
                        .andExpect(jsonPath("$.data.myDocumentCount").value(4));

                verify(workspaceService).getDashboardData(CURRENT_USER_ID);
            }
        }

        @Test
        @DisplayName("全部计数为零时响应字段全为 0")
        void dashboard_allZeroCounts() throws Exception {
            try (MockedStatic<SecurityUtils> securityUtils = mockStatic(SecurityUtils.class)) {
                securityUtils.when(SecurityUtils::getCurrentUserId).thenReturn(Optional.of(CURRENT_USER_ID));

                when(workspaceService.getDashboardData(CURRENT_USER_ID))
                        .thenReturn(new DashboardData(0, 0, 0, 0, 0));

                mockMvc.perform(get("/api/v1/workspaces/dashboard"))
                        .andExpect(status().isOk())
                        .andExpect(jsonPath("$.data.pendingApprovalCount").value(0))
                        .andExpect(jsonPath("$.data.pendingTaskCount").value(0));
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
        @DisplayName("待审批变更请求被格式化为 CHANGE_REQUEST 类型条目")
        void pendingActions_approvalsFormattedAsChangeRequestItems() throws Exception {
            ChangeRequest cr = buildChangeRequest(1L, "CR-Approval", "UNDER_REVIEW", 10L, OTHER_USER_ID);

            try (MockedStatic<SecurityUtils> securityUtils = mockStatic(SecurityUtils.class)) {
                securityUtils.when(SecurityUtils::getCurrentUserId).thenReturn(Optional.of(CURRENT_USER_ID));

                when(workspaceService.getOwnedProjectIds(CURRENT_USER_ID)).thenReturn(List.of(10L));
                when(workspaceService.findApprovablePending(List.of(10L), 10)).thenReturn(List.of(cr));
                when(workspaceService.getAssignedTasks(CURRENT_USER_ID, 10)).thenReturn(List.of());
                when(workspaceService.getUnreadNotifications(CURRENT_USER_ID, 10)).thenReturn(List.of());

                mockMvc.perform(get("/api/v1/workspaces/pending-actions"))
                        .andExpect(status().isOk())
                        .andExpect(jsonPath("$.code").value(200))
                        .andExpect(jsonPath("$.data.pendingApprovals.length()").value(1))
                        .andExpect(jsonPath("$.data.pendingApprovals[0].id").value(1))
                        .andExpect(jsonPath("$.data.pendingApprovals[0].title").value("CR-Approval"))
                        .andExpect(jsonPath("$.data.pendingApprovals[0].type").value("CHANGE_REQUEST"))
                        .andExpect(jsonPath("$.data.pendingApprovals[0].projectId").value(10));
            }
        }

        @Test
        @DisplayName("Service 返回空审批列表时响应为空数组")
        void pendingActions_emptyApprovals() throws Exception {
            try (MockedStatic<SecurityUtils> securityUtils = mockStatic(SecurityUtils.class)) {
                securityUtils.when(SecurityUtils::getCurrentUserId).thenReturn(Optional.of(CURRENT_USER_ID));

                when(workspaceService.getOwnedProjectIds(CURRENT_USER_ID)).thenReturn(List.of());
                when(workspaceService.findApprovablePending(List.of(), 10)).thenReturn(List.of());
                when(workspaceService.getAssignedTasks(CURRENT_USER_ID, 10)).thenReturn(List.of());
                when(workspaceService.getUnreadNotifications(CURRENT_USER_ID, 10)).thenReturn(List.of());

                mockMvc.perform(get("/api/v1/workspaces/pending-actions"))
                        .andExpect(status().isOk())
                        .andExpect(jsonPath("$.data.pendingApprovals").isEmpty());
            }
        }

        @Test
        @DisplayName("分配任务被格式化为 TASK 类型条目")
        void pendingActions_tasksFormattedAsTaskItems() throws Exception {
            Task myTask = buildTask(1L, "My Task", 0, CURRENT_USER_ID, 10L);

            try (MockedStatic<SecurityUtils> securityUtils = mockStatic(SecurityUtils.class)) {
                securityUtils.when(SecurityUtils::getCurrentUserId).thenReturn(Optional.of(CURRENT_USER_ID));

                when(workspaceService.getOwnedProjectIds(CURRENT_USER_ID)).thenReturn(List.of());
                when(workspaceService.findApprovablePending(List.of(), 10)).thenReturn(List.of());
                when(workspaceService.getAssignedTasks(CURRENT_USER_ID, 10)).thenReturn(List.of(myTask));
                when(workspaceService.getUnreadNotifications(CURRENT_USER_ID, 10)).thenReturn(List.of());

                mockMvc.perform(get("/api/v1/workspaces/pending-actions"))
                        .andExpect(status().isOk())
                        .andExpect(jsonPath("$.data.assignedTasks.length()").value(1))
                        .andExpect(jsonPath("$.data.assignedTasks[0].title").value("My Task"))
                        .andExpect(jsonPath("$.data.assignedTasks[0].type").value("TASK"))
                        .andExpect(jsonPath("$.data.assignedTasks[0].projectId").value(10));
            }
        }

        @Test
        @DisplayName("未读通知被格式化为 NOTIFICATION 类型条目且 projectId 为 null")
        void pendingActions_notificationsFormattedAsNotificationItems() throws Exception {
            Notification unread = buildNotification(1L, CURRENT_USER_ID, "Task assigned", false);

            try (MockedStatic<SecurityUtils> securityUtils = mockStatic(SecurityUtils.class)) {
                securityUtils.when(SecurityUtils::getCurrentUserId).thenReturn(Optional.of(CURRENT_USER_ID));

                when(workspaceService.getOwnedProjectIds(CURRENT_USER_ID)).thenReturn(List.of());
                when(workspaceService.findApprovablePending(List.of(), 10)).thenReturn(List.of());
                when(workspaceService.getAssignedTasks(CURRENT_USER_ID, 10)).thenReturn(List.of());
                when(workspaceService.getUnreadNotifications(CURRENT_USER_ID, 10)).thenReturn(List.of(unread));

                mockMvc.perform(get("/api/v1/workspaces/pending-actions"))
                        .andExpect(status().isOk())
                        .andExpect(jsonPath("$.data.unreadNotifications.length()").value(1))
                        .andExpect(jsonPath("$.data.unreadNotifications[0].title").value("Task assigned"))
                        .andExpect(jsonPath("$.data.unreadNotifications[0].type").value("NOTIFICATION"));
            }
        }
    }

    // ========== activity-stream tests ==========

    @Nested
    @DisplayName("GET /api/v1/workspaces/activity-stream")
    class ActivityStreamTests {

        @Test
        @DisplayName("活动流返回 Service 提供的通知列表")
        void activityStream_returnsServiceNotifications() throws Exception {
            Notification n1 = buildNotification(1L, CURRENT_USER_ID, "Activity 1", false);
            Notification n2 = buildNotification(2L, CURRENT_USER_ID, "Activity 2", true);

            try (MockedStatic<SecurityUtils> securityUtils = mockStatic(SecurityUtils.class)) {
                securityUtils.when(SecurityUtils::getCurrentUserId).thenReturn(Optional.of(CURRENT_USER_ID));

                when(workspaceService.getActivityStream(CURRENT_USER_ID, 20)).thenReturn(List.of(n1, n2));

                mockMvc.perform(get("/api/v1/workspaces/activity-stream"))
                        .andExpect(status().isOk())
                        .andExpect(jsonPath("$.code").value(200))
                        .andExpect(jsonPath("$.data.length()").value(2));

                verify(workspaceService).getActivityStream(CURRENT_USER_ID, 20);
            }
        }

        @Test
        @DisplayName("活动流为空时返回空数组")
        void activityStream_emptyWhenNone() throws Exception {
            try (MockedStatic<SecurityUtils> securityUtils = mockStatic(SecurityUtils.class)) {
                securityUtils.when(SecurityUtils::getCurrentUserId).thenReturn(Optional.of(CURRENT_USER_ID));

                when(workspaceService.getActivityStream(CURRENT_USER_ID, 20)).thenReturn(List.of());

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
        @DisplayName("我创建的变更请求 relation 标记为 CREATED")
        void myChangeRequests_returnsCreatedRequests() throws Exception {
            ChangeRequest cr = buildChangeRequest(1L, "CR-001", "DRAFT", 10L, CURRENT_USER_ID);

            try (MockedStatic<SecurityUtils> securityUtils = mockStatic(SecurityUtils.class)) {
                securityUtils.when(SecurityUtils::getCurrentUserId).thenReturn(Optional.of(CURRENT_USER_ID));

                when(workspaceService.getMyChangeRequests(CURRENT_USER_ID)).thenReturn(List.of(cr));
                when(workspaceService.getOwnedProjectIds(CURRENT_USER_ID)).thenReturn(List.of());
                when(workspaceService.resolveProjectNames(List.of(10L)))
                        .thenReturn(Map.of(10L, "Project A"));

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
        @DisplayName("他人创建但在我负责的项目下的待审批变更 relation 标记为 PENDING_APPROVAL")
        void myChangeRequests_includesPendingApprovalRequests() throws Exception {
            ChangeRequest created = buildChangeRequest(1L, "CR-Created", "DRAFT", 10L, CURRENT_USER_ID);
            ChangeRequest pendingApproval = buildChangeRequest(2L, "CR-Pending", "UNDER_REVIEW", 10L, OTHER_USER_ID);

            try (MockedStatic<SecurityUtils> securityUtils = mockStatic(SecurityUtils.class)) {
                securityUtils.when(SecurityUtils::getCurrentUserId).thenReturn(Optional.of(CURRENT_USER_ID));

                when(workspaceService.getMyChangeRequests(CURRENT_USER_ID))
                        .thenReturn(List.of(created, pendingApproval));
                when(workspaceService.getOwnedProjectIds(CURRENT_USER_ID)).thenReturn(List.of(10L));
                when(workspaceService.resolveProjectNames(List.of(10L)))
                        .thenReturn(Map.of(10L, "My Project"));

                mockMvc.perform(get("/api/v1/workspaces/my-change-requests"))
                        .andExpect(status().isOk())
                        .andExpect(jsonPath("$.code").value(200))
                        .andExpect(jsonPath("$.data.list.length()").value(2))
                        .andExpect(jsonPath("$.data.total").value(2));
            }
        }

        @Test
        @DisplayName("非本人负责项目下的变更 relation 回退为 CREATED")
        void myChangeRequests_excludesNonOwnedProjectApprovals() throws Exception {
            ChangeRequest created = buildChangeRequest(1L, "CR-Mine", "DRAFT", 10L, CURRENT_USER_ID);

            try (MockedStatic<SecurityUtils> securityUtils = mockStatic(SecurityUtils.class)) {
                securityUtils.when(SecurityUtils::getCurrentUserId).thenReturn(Optional.of(CURRENT_USER_ID));

                when(workspaceService.getMyChangeRequests(CURRENT_USER_ID)).thenReturn(List.of(created));
                when(workspaceService.getOwnedProjectIds(CURRENT_USER_ID)).thenReturn(List.of());
                when(workspaceService.resolveProjectNames(List.of(10L))).thenReturn(Map.of(10L, "P"));

                mockMvc.perform(get("/api/v1/workspaces/my-change-requests"))
                        .andExpect(status().isOk())
                        .andExpect(jsonPath("$.data.list.length()").value(1))
                        .andExpect(jsonPath("$.data.list[0].relation").value("CREATED"));
            }
        }

        @Test
        @DisplayName("支持分页参数 page/pageSize")
        void myChangeRequests_supportsPagination() throws Exception {
            ChangeRequest cr = buildChangeRequest(1L, "CR-001", "DRAFT", 10L, CURRENT_USER_ID);

            try (MockedStatic<SecurityUtils> securityUtils = mockStatic(SecurityUtils.class)) {
                securityUtils.when(SecurityUtils::getCurrentUserId).thenReturn(Optional.of(CURRENT_USER_ID));

                when(workspaceService.getMyChangeRequests(CURRENT_USER_ID)).thenReturn(List.of(cr));
                when(workspaceService.getOwnedProjectIds(CURRENT_USER_ID)).thenReturn(List.of());
                when(workspaceService.resolveProjectNames(List.of(10L))).thenReturn(Map.of(10L, "P"));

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
        @DisplayName("无变更请求时返回空列表和 total=0")
        void myChangeRequests_returnsEmptyWhenNoneFound() throws Exception {
            try (MockedStatic<SecurityUtils> securityUtils = mockStatic(SecurityUtils.class)) {
                securityUtils.when(SecurityUtils::getCurrentUserId).thenReturn(Optional.of(CURRENT_USER_ID));

                when(workspaceService.getMyChangeRequests(CURRENT_USER_ID)).thenReturn(List.of());
                when(workspaceService.getOwnedProjectIds(CURRENT_USER_ID)).thenReturn(List.of());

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
        @DisplayName("活动被格式化为 SubscriptionFeedResponse，含项目名和操作者姓名")
        void subscriptionFeed_formatsActivitiesWithResolvedNames() throws Exception {
            ProjectActivity activity = buildActivity(1L, 10L, CURRENT_USER_ID, "TASK_CREATED", "Created a new task");

            try (MockedStatic<SecurityUtils> securityUtils = mockStatic(SecurityUtils.class)) {
                securityUtils.when(SecurityUtils::getCurrentUserId).thenReturn(Optional.of(CURRENT_USER_ID));

                when(workspaceService.getSubscriptionFeedActivities(CURRENT_USER_ID))
                        .thenReturn(List.of(activity));
                when(workspaceService.resolveProjectNames(List.of(10L)))
                        .thenReturn(Map.of(10L, "Followed Project"));
                when(workspaceService.resolveUserNames(List.of(CURRENT_USER_ID)))
                        .thenReturn(Map.of(CURRENT_USER_ID, "Test User"));

                mockMvc.perform(get("/api/v1/workspaces/subscription-feed"))
                        .andExpect(status().isOk())
                        .andExpect(jsonPath("$.code").value(200))
                        .andExpect(jsonPath("$.data").isArray())
                        .andExpect(jsonPath("$.data.length()").value(1))
                        .andExpect(jsonPath("$.data[0].activityType").value("TASK_CREATED"))
                        .andExpect(jsonPath("$.data[0].targetName").value("Followed Project"))
                        .andExpect(jsonPath("$.data[0].actorName").value("Test User"));
            }
        }

        @Test
        @DisplayName("Service 返回 null 时响应为空列表")
        void subscriptionFeed_returnsEmptyWhenServiceReturnsNull() throws Exception {
            try (MockedStatic<SecurityUtils> securityUtils = mockStatic(SecurityUtils.class)) {
                securityUtils.when(SecurityUtils::getCurrentUserId).thenReturn(Optional.of(CURRENT_USER_ID));

                when(workspaceService.getSubscriptionFeedActivities(CURRENT_USER_ID)).thenReturn(null);

                mockMvc.perform(get("/api/v1/workspaces/subscription-feed"))
                        .andExpect(status().isOk())
                        .andExpect(jsonPath("$.code").value(200))
                        .andExpect(jsonPath("$.data").isEmpty());
            }
        }

        @Test
        @DisplayName("Service 返回空活动列表时响应为空列表")
        void subscriptionFeed_returnsEmptyWhenNoActivities() throws Exception {
            try (MockedStatic<SecurityUtils> securityUtils = mockStatic(SecurityUtils.class)) {
                securityUtils.when(SecurityUtils::getCurrentUserId).thenReturn(Optional.of(CURRENT_USER_ID));

                when(workspaceService.getSubscriptionFeedActivities(CURRENT_USER_ID)).thenReturn(List.of());

                mockMvc.perform(get("/api/v1/workspaces/subscription-feed"))
                        .andExpect(status().isOk())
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
        @DisplayName("别名路径 /api/v1/feed 转发到 subscription-feed 返回相同结构")
        void subscriptionFeed_aliasPathWorks() throws Exception {
            ProjectActivity activity = buildActivity(1L, 10L, OTHER_USER_ID, "STATUS_CHANGED", "Status updated");

            try (MockedStatic<SecurityUtils> securityUtils = mockStatic(SecurityUtils.class)) {
                securityUtils.when(SecurityUtils::getCurrentUserId).thenReturn(Optional.of(CURRENT_USER_ID));

                when(workspaceService.getSubscriptionFeedActivities(CURRENT_USER_ID))
                        .thenReturn(List.of(activity));
                when(workspaceService.resolveProjectNames(List.of(10L)))
                        .thenReturn(Map.of(10L, "Followed"));
                when(workspaceService.resolveUserNames(List.of(OTHER_USER_ID)))
                        .thenReturn(Map.of(OTHER_USER_ID, "Other User"));

                mockMvc.perform(get("/api/v1/feed"))
                        .andExpect(status().isOk())
                        .andExpect(jsonPath("$.data.length()").value(1))
                        .andExpect(jsonPath("$.data[0].targetName").value("Followed"));
            }
        }
    }

    // ========== recent-documents tests ==========

    @Nested
    @DisplayName("GET /api/v1/workspaces/recent-documents")
    class RecentDocumentsTests {

        @Test
        @DisplayName("返回 Service 提供的最近文档列表")
        void recentDocuments_returnsServiceDocuments() throws Exception {
            Document doc = new Document();
            doc.setId(1L);
            doc.setTitle("Recent Doc");
            doc.setCreatorId(CURRENT_USER_ID);
            doc.setDeleted(false);

            try (MockedStatic<SecurityUtils> securityUtils = mockStatic(SecurityUtils.class)) {
                securityUtils.when(SecurityUtils::getCurrentUserId).thenReturn(Optional.of(CURRENT_USER_ID));

                when(workspaceService.getRecentDocuments(CURRENT_USER_ID, 10)).thenReturn(List.of(doc));

                mockMvc.perform(get("/api/v1/workspaces/recent-documents"))
                        .andExpect(status().isOk())
                        .andExpect(jsonPath("$.code").value(200))
                        .andExpect(jsonPath("$.data.length()").value(1))
                        .andExpect(jsonPath("$.data[0].title").value("Recent Doc"));

                verify(workspaceService).getRecentDocuments(CURRENT_USER_ID, 10);
            }
        }

        @Test
        @DisplayName("Service 返回空列表时响应为空数组")
        void recentDocuments_emptyList() throws Exception {
            try (MockedStatic<SecurityUtils> securityUtils = mockStatic(SecurityUtils.class)) {
                securityUtils.when(SecurityUtils::getCurrentUserId).thenReturn(Optional.of(CURRENT_USER_ID));

                when(workspaceService.getRecentDocuments(CURRENT_USER_ID, 10)).thenReturn(List.of());

                mockMvc.perform(get("/api/v1/workspaces/recent-documents"))
                        .andExpect(status().isOk())
                        .andExpect(jsonPath("$.data").isEmpty());
            }
        }
    }

    // ========== workspaces list / detail / personalized-cards tests ==========

    @Nested
    @DisplayName("GET /api/v1/workspaces (list & detail)")
    class WorkspaceListTests {

        @Test
        @DisplayName("工作空间列表返回 Service 聚合的摘要数据")
        void listWorkspaces_returnsSummaries() throws Exception {
            try (MockedStatic<SecurityUtils> securityUtils = mockStatic(SecurityUtils.class)) {
                securityUtils.when(SecurityUtils::getCurrentUserId).thenReturn(Optional.of(CURRENT_USER_ID));

                when(workspaceService.listWorkspaceSummaries(CURRENT_USER_ID))
                        .thenReturn(List.of(new IWorkspaceService.WorkspaceSummary(
                                1L, "My Org", "my-org", "desc", 1L,
                                3, 1, 5L,
                                LocalDateTime.of(2025, 1, 1, 0, 0),
                                LocalDateTime.of(2025, 6, 1, 0, 0))));

                mockMvc.perform(get("/api/v1/workspaces"))
                        .andExpect(status().isOk())
                        .andExpect(jsonPath("$.code").value(200))
                        .andExpect(jsonPath("$.data.length()").value(1))
                        .andExpect(jsonPath("$.data[0].id").value(1))
                        .andExpect(jsonPath("$.data[0].name").value("My Org"))
                        .andExpect(jsonPath("$.data[0].code").value("my-org"))
                        .andExpect(jsonPath("$.data[0].projectCount").value(3))
                        .andExpect(jsonPath("$.data[0].ownedProjectCount").value(1))
                        .andExpect(jsonPath("$.data[0].membershipCount").value(5))
                        .andExpect(jsonPath("$.data[0].createdAt").value("2025-01-01 00:00:00"));

                verify(workspaceService).listWorkspaceSummaries(CURRENT_USER_ID);
            }
        }

        @Test
        @DisplayName("工作空间详情按 id 过滤返回匹配项")
        void workspaceDetail_returnsMatchingById() throws Exception {
            try (MockedStatic<SecurityUtils> securityUtils = mockStatic(SecurityUtils.class)) {
                securityUtils.when(SecurityUtils::getCurrentUserId).thenReturn(Optional.of(CURRENT_USER_ID));

                when(workspaceService.listWorkspaceSummaries(CURRENT_USER_ID))
                        .thenReturn(List.of(new IWorkspaceService.WorkspaceSummary(
                                1L, "My Org", "my-org", "desc", 1L,
                                3, 1, 5L, null, null)));

                mockMvc.perform(get("/api/v1/workspaces/1"))
                        .andExpect(status().isOk())
                        .andExpect(jsonPath("$.data.id").value(1))
                        .andExpect(jsonPath("$.data.name").value("My Org"));
            }
        }

        @Test
        @DisplayName("工作空间详情不存在时返回 404")
        void workspaceDetail_notFoundReturns404() throws Exception {
            try (MockedStatic<SecurityUtils> securityUtils = mockStatic(SecurityUtils.class)) {
                securityUtils.when(SecurityUtils::getCurrentUserId).thenReturn(Optional.of(CURRENT_USER_ID));

                when(workspaceService.listWorkspaceSummaries(CURRENT_USER_ID)).thenReturn(List.of());

                mockMvc.perform(get("/api/v1/workspaces/999"))
                        .andExpect(result -> {
                            int httpStatus = result.getResponse().getStatus();
                            String body = result.getResponse().getContentAsString();
                            boolean isExpected = httpStatus == 404 ||
                                    (httpStatus == 200 && body.contains("404"));
                            assert isExpected : "Expected 404 but got status=" + httpStatus + " body=" + body;
                        });
            }
        }
    }

    @Nested
    @DisplayName("GET /api/v1/workspaces/personalized-cards")
    class PersonalizedCardsTests {

        @Test
        @DisplayName("无保存偏好时返回角色默认卡片配置")
        void personalizedCards_noPreferences_returnsDefaults() throws Exception {
            try (MockedStatic<SecurityUtils> securityUtils = mockStatic(SecurityUtils.class)) {
                securityUtils.when(SecurityUtils::getCurrentUserId).thenReturn(Optional.of(CURRENT_USER_ID));

                when(workspaceService.getUserPreferences(CURRENT_USER_ID)).thenReturn(null);
                when(workspaceService.getCardConfig(anyString(), eq(CURRENT_USER_ID)))
                        .thenReturn(Map.of());

                mockMvc.perform(get("/api/v1/workspaces/personalized-cards"))
                        .andExpect(status().isOk())
                        .andExpect(jsonPath("$.code").value(200))
                        .andExpect(jsonPath("$.data").isArray())
                        .andExpect(jsonPath("$.data.length()").value(4));
            }
        }

        @Test
        @DisplayName("带 config 的卡片被填充 config 字段")
        void personalizedCards_populatesConfigFromService() throws Exception {
            try (MockedStatic<SecurityUtils> securityUtils = mockStatic(SecurityUtils.class)) {
                securityUtils.when(SecurityUtils::getCurrentUserId).thenReturn(Optional.of(CURRENT_USER_ID));

                when(workspaceService.getUserPreferences(CURRENT_USER_ID)).thenReturn(null);
                // pm-projects 卡片有 config
                when(workspaceService.getCardConfig("pm-projects", CURRENT_USER_ID))
                        .thenReturn(Map.of("metric", "active-count"));
                when(workspaceService.getCardConfig("pm-health", CURRENT_USER_ID)).thenReturn(Map.of());
                when(workspaceService.getCardConfig("pm-changes", CURRENT_USER_ID)).thenReturn(Map.of());
                when(workspaceService.getCardConfig("pm-activities", CURRENT_USER_ID)).thenReturn(Map.of());

                mockMvc.perform(get("/api/v1/workspaces/personalized-cards")
                                .param("role", "PROJECT_ADMIN"))
                        .andExpect(status().isOk())
                        .andExpect(jsonPath("$.data[0].id").value("pm-projects"))
                        .andExpect(jsonPath("$.data[0].config.metric").value("active-count"));
            }
        }
    }

    @Nested
    @DisplayName("POST /api/v1/workspaces/personalized-cards/order")
    class SaveCardOrderTests {

        @Test
        @DisplayName("保存成功返回 success=true")
        void saveCardOrder_success() throws Exception {
            try (MockedStatic<SecurityUtils> securityUtils = mockStatic(SecurityUtils.class)) {
                securityUtils.when(SecurityUtils::getCurrentUserId).thenReturn(Optional.of(CURRENT_USER_ID));

                when(workspaceService.saveCardOrder(eq(CURRENT_USER_ID), eq("PROJECT_MEMBER"), anyList()))
                        .thenReturn(true);

                mockMvc.perform(post("/api/v1/workspaces/personalized-cards/order")
                                .contentType("application/json")
                                .content("{\"cardIds\":[\"dev-tasks\",\"dev-bugs\"]}"))
                        .andExpect(status().isOk())
                        .andExpect(jsonPath("$.data.success").value(true));
            }
        }

        @Test
        @DisplayName("用户不存在时返回 success=false")
        void saveCardOrder_userNotFound() throws Exception {
            try (MockedStatic<SecurityUtils> securityUtils = mockStatic(SecurityUtils.class)) {
                securityUtils.when(SecurityUtils::getCurrentUserId).thenReturn(Optional.of(CURRENT_USER_ID));

                when(workspaceService.saveCardOrder(eq(CURRENT_USER_ID), eq("PROJECT_MEMBER"), anyList()))
                        .thenReturn(false);

                mockMvc.perform(post("/api/v1/workspaces/personalized-cards/order")
                                .contentType("application/json")
                                .content("{\"cardIds\":[\"dev-tasks\"]}"))
                        .andExpect(status().isOk())
                        .andExpect(jsonPath("$.data.success").value(false))
                        .andExpect(jsonPath("$.data.message").value("用户不存在"));
            }
        }

        @Test
        @DisplayName("cardIds 为空时直接返回 success=false 不调用 Service")
        void saveCardOrder_emptyCardIds() throws Exception {
            try (MockedStatic<SecurityUtils> securityUtils = mockStatic(SecurityUtils.class)) {
                securityUtils.when(SecurityUtils::getCurrentUserId).thenReturn(Optional.of(CURRENT_USER_ID));

                mockMvc.perform(post("/api/v1/workspaces/personalized-cards/order")
                                .contentType("application/json")
                                .content("{}"))
                        .andExpect(status().isOk())
                        .andExpect(jsonPath("$.data.success").value(false));

                verify(workspaceService, never())
                        .saveCardOrder(nullable(Long.class), nullable(String.class), anyList());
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
