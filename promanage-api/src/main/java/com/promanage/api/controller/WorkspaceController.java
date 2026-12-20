package com.promanage.api.controller;

import com.promanage.api.dto.request.SaveCardOrderRequest;
import com.promanage.api.dto.response.MyChangeRequestsResponse;
import com.promanage.api.dto.response.PendingActionsResponse;
import com.promanage.api.dto.response.PendingActionsResponse.PendingItem;
import com.promanage.api.dto.response.SubscriptionFeedResponse;
import com.promanage.api.dto.response.WorkspaceDashboardResponse;
import com.promanage.common.domain.Result;
import com.promanage.common.domain.ResultCode;
import com.promanage.common.exception.BusinessException;
import com.promanage.common.result.PageResult;
import com.promanage.infrastructure.security.SecurityUtils;
import com.promanage.service.IWorkspaceService;
import jakarta.validation.Valid;
import com.promanage.service.IWorkspaceService.DashboardData;
import com.promanage.service.IWorkspaceService.WorkspaceSummary;
import com.promanage.service.entity.ChangeRequest;
import com.promanage.service.entity.Document;
import com.promanage.service.entity.Notification;
import com.promanage.service.entity.ProjectActivity;
import com.promanage.service.entity.Task;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

@Slf4j
@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
@Tag(name = "工作台", description = "个人工作台聚合接口")
@PreAuthorize("isAuthenticated()")
public class WorkspaceController {

    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final IWorkspaceService workspaceService;

    @GetMapping("/v1/workspaces")
    @Operation(summary = "工作空间列表", description = "基于组织与项目成员关系返回当前用户可见工作空间")
    public Result<List<Map<String, Object>>> listWorkspaces() {
        final Long userId = currentUserId();
        return Result.success(buildWorkspaceSummaries(userId));
    }

    @GetMapping("/v1/workspaces/{workspaceId}")
    @Operation(summary = "工作空间详情", description = "返回当前用户可见工作空间详情")
    public Result<Map<String, Object>> workspaceDetail(@PathVariable final Long workspaceId) {
        final Long userId = currentUserId();
        return buildWorkspaceSummaries(userId).stream()
                .filter(item -> Objects.equals(workspaceId, item.get("id")))
                .findFirst()
                .map(Result::success)
                .orElseThrow(() -> new BusinessException(ResultCode.NOT_FOUND, "工作空间不存在"));
    }

    @GetMapping("/v1/workspaces/personalized-cards")
    @Operation(summary = "个性化卡片列表", description = "读取当前用户保存的卡片排序，未保存时返回角色默认配置")
    public Result<List<Map<String, Object>>> personalizedCards(@RequestParam(required = false) final String role) {
        final Long userId = currentUserId();
        final String effectiveRole = role == null || role.isBlank() ? "PROJECT_MEMBER" : role;

        final String preferences = workspaceService.getUserPreferences(userId);
        List<Map<String, Object>> cards;
        if (preferences == null || preferences.isBlank()) {
            cards = defaultCardsByRole(effectiveRole);
        } else {
            final List<String> orderedIds = parseCardOrder(preferences, effectiveRole);
            if (orderedIds.isEmpty()) {
                cards = defaultCardsByRole(effectiveRole);
            } else {
                final Map<String, Map<String, Object>> defaultCardMap = defaultCardsByRole(effectiveRole).stream()
                        .collect(Collectors.toMap(card -> String.valueOf(card.get("id")), card -> card, (a, b) -> a, LinkedHashMap::new));
                final List<Map<String, Object>> orderedCards = new ArrayList<>();
                for (final String id : orderedIds) {
                    final Map<String, Object> card = defaultCardMap.remove(id);
                    if (card != null) {
                        orderedCards.add(card);
                    }
                }
                orderedCards.addAll(defaultCardMap.values());
                cards = orderedCards;
            }
        }
        return Result.success(populateCardConfigs(cards, userId));
    }

    @PostMapping("/v1/workspaces/personalized-cards/order")
    @Operation(summary = "保存个性化卡片排序", description = "将当前用户卡片顺序写入 tb_user.preferences JSON 字段")
    public Result<Map<String, Object>> saveCardOrder(
            @Valid @RequestBody(required = false) final SaveCardOrderRequest request,
            @RequestParam(required = false) final String role) {
        final Long userId = currentUserId();
        final String effectiveRole = role == null || role.isBlank() ? "PROJECT_MEMBER" : role;
        final List<String> cardIds = request != null && request.getCardIds() != null ? request.getCardIds() : List.of();

        if (cardIds.isEmpty()) {
            return Result.success(Map.of("success", false, "message", "cardIds 不能为空"));
        }

        final boolean saved = workspaceService.saveCardOrder(userId, effectiveRole, cardIds);
        if (!saved) {
            return Result.success(Map.of("success", false, "message", "用户不存在"));
        }
        return Result.success(Map.of("success", true));
    }

    @GetMapping("/v1/workspaces/dashboard")
    @Operation(summary = "个性化仪表盘", description = "返回当前用户的仪表盘聚合数据")
    public Result<WorkspaceDashboardResponse> dashboard() {
        final Long userId = currentUserId();
        final DashboardData data = workspaceService.getDashboardData(userId);

        return Result.success(WorkspaceDashboardResponse.builder()
                .pendingTaskCount(data.pendingTaskCount())
                .unreadNotificationCount(data.unreadNotificationCount())
                .pendingApprovalCount(data.pendingApprovalCount())
                .subscribedProjectCount(data.subscribedProjectCount())
                .myDocumentCount(data.myDocumentCount())
                .build());
    }

    @GetMapping("/v1/workspaces/pending-actions")
    @Operation(summary = "待处理事项", description = "返回当前用户的待审批、分配任务、未读通知")
    public Result<PendingActionsResponse> pendingActions() {
        final Long userId = currentUserId();

        final List<Long> ownedProjectIds = workspaceService.getOwnedProjectIds(userId);
        final List<ChangeRequest> approvals = workspaceService.findApprovablePending(ownedProjectIds, 10);

        final List<Task> tasks = workspaceService.getAssignedTasks(userId, 10);

        final List<Notification> notifications = workspaceService.getUnreadNotifications(userId, 10);

        return Result.success(PendingActionsResponse.builder()
                .pendingApprovals(approvals.stream()
                        .map(cr -> PendingItem.builder()
                                .id(cr.getId()).title(cr.getTitle())
                                .type("CHANGE_REQUEST").projectId(cr.getProjectId())
                                .createdAt(formatTime(cr.getCreateTime())).build())
                        .collect(Collectors.toList()))
                .assignedTasks(tasks.stream()
                        .map(t -> PendingItem.builder()
                                .id(t.getId()).title(t.getTitle())
                                .type("TASK").projectId(t.getProjectId())
                                .createdAt(formatTime(t.getCreateTime())).build())
                        .collect(Collectors.toList()))
                .unreadNotifications(notifications.stream()
                        .map(n -> PendingItem.builder()
                                .id(n.getId()).title(n.getTitle())
                                .type("NOTIFICATION").projectId(null)
                                .createdAt(formatTime(n.getCreateTime())).build())
                        .collect(Collectors.toList()))
                .build());
    }

    @GetMapping("/v1/workspaces/recent-documents")
    @Operation(summary = "最近文档", description = "返回当前用户最近访问的文档（按实际访问历史排序）")
    public Result<List<Document>> recentDocuments() {
        final Long userId = currentUserId();
        return Result.success(workspaceService.getRecentDocuments(userId, 10));
    }

    @GetMapping("/v1/workspaces/activity-stream")
    @Operation(summary = "活动流", description = "返回当前用户相关的最近活动")
    public Result<List<Notification>> activityStream() {
        final Long userId = currentUserId();
        return Result.success(workspaceService.getActivityStream(userId, 20));
    }

    @GetMapping("/v1/workspaces/my-change-requests")
    @Operation(summary = "我的变更请求聚合视图", description = "返回当前用户创建的或待当前用户审批的变更请求，支持分页")
    public Result<PageResult<MyChangeRequestsResponse>> myChangeRequests(
            @RequestParam(defaultValue = "1") final Integer page,
            @RequestParam(defaultValue = "20") final Integer pageSize) {
        final Long userId = currentUserId();

        final List<ChangeRequest> merged = workspaceService.getMyChangeRequests(userId);

        final List<Long> ownedProjectIds = workspaceService.getOwnedProjectIds(userId);

        final List<Long> allProjectIds = merged.stream()
                .map(ChangeRequest::getProjectId)
                .filter(Objects::nonNull)
                .distinct()
                .collect(Collectors.toList());
        final Map<Long, String> projectNameMap = workspaceService.resolveProjectNames(allProjectIds);

        final List<MyChangeRequestsResponse> allItems = new ArrayList<>();
        for (final ChangeRequest cr : merged) {
            final String relation = userId.equals(cr.getCreatorId()) ? "CREATED"
                    : "UNDER_REVIEW".equals(cr.getStatus()) && ownedProjectIds.contains(cr.getProjectId()) ? "PENDING_APPROVAL" : "CREATED";

            allItems.add(MyChangeRequestsResponse.builder()
                    .id(cr.getId())
                    .title(cr.getTitle())
                    .status(cr.getStatus())
                    .projectName(cr.getProjectId() != null ? projectNameMap.get(cr.getProjectId()) : null)
                    .createdAt(formatTime(cr.getCreateTime()))
                    .updatedAt(formatTime(cr.getUpdateTime()))
                    .relation(relation)
                    .build());
        }

        allItems.sort((a, b) -> {
            if (a.getCreatedAt() == null && b.getCreatedAt() == null) {
                return 0;
            }
            if (a.getCreatedAt() == null) {
                return 1;
            }
            if (b.getCreatedAt() == null) {
                return -1;
            }
            return b.getCreatedAt().compareTo(a.getCreatedAt());
        });

        final int total = allItems.size();
        final int fromIndex = Math.min((page - 1) * pageSize, total);
        final int toIndex = Math.min(fromIndex + pageSize, total);
        final List<MyChangeRequestsResponse> pageList = allItems.subList(fromIndex, toIndex);

        return Result.success(PageResult.of(pageList, (long) total, page, pageSize));
    }

    @GetMapping("/v1/workspaces/subscription-feed")
    @Operation(summary = "订阅内容动态流", description = "返回当前用户订阅的项目和文档的最近活动动态，最多20条。" +
            "优先使用显式关注数据；当用户没有关注记录时，回退到项目成员关系。")
    public Result<List<SubscriptionFeedResponse>> subscriptionFeed() {
        final Long userId = currentUserId();

        final List<ProjectActivity> activities = workspaceService.getSubscriptionFeedActivities(userId);
        if (activities == null || activities.isEmpty()) {
            return Result.success(List.of());
        }

        final List<Long> projectIds = activities.stream()
                .map(ProjectActivity::getProjectId)
                .filter(Objects::nonNull)
                .distinct()
                .collect(Collectors.toList());
        final Map<Long, String> projectNameMap = workspaceService.resolveProjectNames(projectIds);

        final List<Long> actorIds = activities.stream()
                .map(ProjectActivity::getUserId)
                .filter(Objects::nonNull)
                .distinct()
                .collect(Collectors.toList());
        final Map<Long, String> actorNameMap = workspaceService.resolveUserNames(actorIds);

        final List<SubscriptionFeedResponse> feed = activities.stream()
                .map(activity -> SubscriptionFeedResponse.builder()
                        .id(activity.getId())
                        .activityType(activity.getActivityType())
                        .content(activity.getContent())
                        .targetName(activity.getProjectId() != null ? projectNameMap.get(activity.getProjectId()) : null)
                        .actorName(activity.getUserId() != null ? actorNameMap.get(activity.getUserId()) : null)
                        .createdAt(formatTime(activity.getCreateTime()))
                        .build())
                .collect(Collectors.toList());

        return Result.success(feed);
    }

    @GetMapping("/v1/feed")
    @Operation(summary = "订阅内容动态流（兼容别名）", description = "兼容前端历史路径，转发到 /api/v1/workspaces/subscription-feed")
    public Result<List<SubscriptionFeedResponse>> subscriptionFeedAlias() {
        return subscriptionFeed();
    }

    private Long currentUserId() {
        return SecurityUtils.getCurrentUserId()
                .orElseThrow(() -> new BusinessException(ResultCode.UNAUTHORIZED, "用户未登录"));
    }

    private List<Map<String, Object>> buildWorkspaceSummaries(final Long userId) {
        final List<WorkspaceSummary> summaries = workspaceService.listWorkspaceSummaries(userId);
        final List<Map<String, Object>> result = new ArrayList<>();
        for (final WorkspaceSummary s : summaries) {
            final Map<String, Object> workspace = new LinkedHashMap<>();
            workspace.put("id", s.id());
            workspace.put("name", s.name());
            workspace.put("code", s.code());
            workspace.put("description", s.description());
            workspace.put("status", "ACTIVE");
            workspace.put("organizationId", s.organizationId());
            workspace.put("projectCount", s.projectCount());
            workspace.put("ownedProjectCount", s.ownedProjectCount());
            workspace.put("membershipCount", s.membershipCount());
            workspace.put("createdAt", formatTime(s.createdAt()));
            workspace.put("updatedAt", formatTime(s.updatedAt()));
            result.add(workspace);
        }
        return result;
    }

    private String formatTime(final LocalDateTime time) {
        return time != null ? time.format(FMT) : null;
    }

    @SuppressWarnings("unchecked")
    private List<String> parseCardOrder(final String preferences, final String role) {
        try {
            final Map<String, Object> root = new com.fasterxml.jackson.databind.ObjectMapper().readValue(preferences, Map.class);
            final Object workspaceObj = root.get("workspace");
            if (!(workspaceObj instanceof Map<?, ?> workspaceMap)) {
                return List.of();
            }
            final Object roleObj = workspaceMap.get(role);
            if (!(roleObj instanceof List<?> list)) {
                return List.of();
            }
            return list.stream().map(String::valueOf).collect(Collectors.toList());
        } catch (Exception ex) {
            log.warn("解析用户 preferences 失败: {}", ex.getMessage());
            return List.of();
        }
    }

    private List<Map<String, Object>> defaultCardsByRole(final String role) {
        // 规范角色码：SUPER_ADMIN / ORGANIZATION_ADMIN / PROJECT_ADMIN / PROJECT_MEMBER
        // 开发者视图映射到 PROJECT_MEMBER（项目成员=一线开发者）
        if ("PROJECT_MEMBER".equals(role) || "ROLE_DEVELOPER".equals(role)) {
            return List.of(
                    card("dev-tasks", "待办任务", "METRIC", "DevTaskMetricCard", "PROJECT_MEMBER", "small"),
                    card("dev-bugs", "活跃缺陷", "METRIC", "DevBugMetricCard", "PROJECT_MEMBER", "small"),
                    card("dev-prs", "PR评审", "METRIC", "DevPrMetricCard", "PROJECT_MEMBER", "small"),
                    card("dev-defects", "缺陷与流水线", "LIST", "DevDefectPipelineCard", "PROJECT_MEMBER", "large")
            );
        }
        // 项目管理员视图
        if ("PROJECT_ADMIN".equals(role) || "ORGANIZATION_ADMIN".equals(role)) {
            return List.of(
                    card("pm-projects", "活跃项目", "METRIC", "PmProjectsCard", "PROJECT_ADMIN", "small"),
                    card("pm-health", "项目健康度", "METRIC", "PmHealthCard", "PROJECT_ADMIN", "small"),
                    card("pm-changes", "待决变更", "METRIC", "PmChangesCard", "PROJECT_ADMIN", "small"),
                    card("pm-activities", "项目动态流", "LIST", "PmActivitiesCard", "PROJECT_ADMIN", "large")
            );
        }
        // 兼容旧前端传入的 QA 角色码（过渡期，规范 4 角色无 QA 专属）
        if ("ROLE_QA".equals(role)) {
            return List.of(
                    card("qa-cases", "测试用例库", "METRIC", "QaCasesCard", "PROJECT_MEMBER", "small"),
                    card("qa-executions", "执行历史记录", "METRIC", "QaExecutionsCard", "PROJECT_MEMBER", "small"),
                    card("qa-pipelines", "流水线监控", "METRIC", "QaPipelinesCard", "PROJECT_MEMBER", "small"),
                    card("qa-queue", "测试任务排队", "LIST", "QaQueueCard", "PROJECT_MEMBER", "large")
            );
        }
        // 默认：通用管理员视图
        return List.of(
                card("pm-projects", "活跃项目", "METRIC", "PmProjectsCard", "PROJECT_ADMIN", "small"),
                card("pm-health", "项目健康度", "METRIC", "PmHealthCard", "PROJECT_ADMIN", "small"),
                card("pm-changes", "待决变更", "METRIC", "PmChangesCard", "PROJECT_ADMIN", "small"),
                card("pm-activities", "项目动态流", "LIST", "PmActivitiesCard", "PROJECT_ADMIN", "large")
        );
    }

    private Map<String, Object> card(final String id, final String title, final String type, final String componentName, final String role, final String size) {
        final Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", id);
        m.put("title", title);
        m.put("type", type);
        m.put("componentName", componentName);
        m.put("role", role);
        m.put("size", size);
        return m;
    }

    private List<Map<String, Object>> populateCardConfigs(final List<Map<String, Object>> cards, final Long userId) {
        final List<Map<String, Object>> populated = new ArrayList<>();
        for (final Map<String, Object> card : cards) {
            final Map<String, Object> cardCopy = new LinkedHashMap<>(card);
            final Map<String, Object> config = workspaceService.getCardConfig(String.valueOf(card.get("id")), userId);
            if (config != null && !config.isEmpty()) {
                cardCopy.put("config", config);
            }
            populated.add(cardCopy);
        }
        return populated;
    }
}
