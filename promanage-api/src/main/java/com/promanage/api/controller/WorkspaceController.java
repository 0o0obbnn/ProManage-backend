package com.promanage.api.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.promanage.api.dto.response.MyChangeRequestsResponse;
import com.promanage.api.dto.response.PendingActionsResponse;
import com.promanage.api.dto.response.PendingActionsResponse.PendingItem;
import com.promanage.api.dto.response.SubscriptionFeedResponse;
import com.promanage.api.dto.response.WorkspaceDashboardResponse;
import com.promanage.common.domain.Result;
import com.promanage.common.domain.ResultCode;
import com.promanage.common.entity.Organization;
import com.promanage.common.entity.User;
import com.promanage.common.exception.BusinessException;
import com.promanage.common.result.PageResult;
import com.promanage.infrastructure.security.SecurityUtils;
import com.promanage.service.IProjectService;
import com.promanage.service.entity.ChangeRequest;
import com.promanage.service.entity.Document;
import com.promanage.service.entity.Notification;
import com.promanage.service.entity.Project;
import com.promanage.service.entity.ProjectActivity;
import com.promanage.service.entity.ProjectMember;
import com.promanage.service.entity.Task;
import com.promanage.service.mapper.ChangeRequestMapper;
import com.promanage.service.mapper.DocumentMapper;
import com.promanage.service.mapper.NotificationMapper;
import com.promanage.service.mapper.OrganizationMapper;
import com.promanage.service.mapper.ProjectMemberMapper;
import com.promanage.service.mapper.ProjectActivityMapper;
import com.promanage.service.mapper.ProjectMapper;
import com.promanage.service.mapper.TaskMapper;
import com.promanage.service.mapper.UserMapper;
import com.promanage.service.IDocumentAccessLogService;
import com.promanage.service.ISubscriptionService;
import com.promanage.service.IUserService;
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

import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

@Slf4j
@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
@Tag(name = "工作台", description = "个人工作台聚合接口")
@PreAuthorize("isAuthenticated()")
public class WorkspaceController {

    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final TaskMapper taskMapper;
    private final NotificationMapper notificationMapper;
    private final ChangeRequestMapper changeRequestMapper;
    private final DocumentMapper documentMapper;
    private final IDocumentAccessLogService documentAccessLogService;
    private final ProjectActivityMapper projectActivityMapper;
    private final ProjectMapper projectMapper;
    private final ProjectMemberMapper projectMemberMapper;
    private final OrganizationMapper organizationMapper;
    private final UserMapper userMapper;
    private final IProjectService projectService;
    private final IUserService userService;
    private final ISubscriptionService subscriptionService;

    @GetMapping("/v1/workspaces")
    @Operation(summary = "工作空间列表", description = "基于组织与项目成员关系返回当前用户可见工作空间")
    public Result<List<Map<String, Object>>> listWorkspaces() {
        Long userId = currentUserId();
        return Result.success(buildWorkspaceSummaries(userId));
    }

    @GetMapping("/v1/workspaces/{workspaceId}")
    @Operation(summary = "工作空间详情", description = "返回当前用户可见工作空间详情")
    public Result<Map<String, Object>> workspaceDetail(@PathVariable Long workspaceId) {
        Long userId = currentUserId();
        return buildWorkspaceSummaries(userId).stream()
                .filter(item -> Objects.equals(workspaceId, item.get("id")))
                .findFirst()
                .map(Result::success)
                .orElseThrow(() -> new BusinessException(ResultCode.NOT_FOUND, "工作空间不存在"));
    }

    @GetMapping("/v1/workspaces/personalized-cards")
    @Operation(summary = "个性化卡片列表", description = "读取当前用户保存的卡片排序，未保存时返回角色默认配置")
    public Result<List<Map<String, Object>>> personalizedCards(@RequestParam(required = false) String role) {
        Long userId = currentUserId();
        User currentUser = userMapper.selectById(userId);
        String effectiveRole = role == null || role.isBlank() ? "PROJECT_MEMBER" : role;

        List<Map<String, Object>> cards;
        if (currentUser == null || currentUser.getPreferences() == null || currentUser.getPreferences().isBlank()) {
            cards = defaultCardsByRole(effectiveRole);
        } else {
            List<String> orderedIds = parseCardOrder(currentUser.getPreferences(), effectiveRole);
            if (orderedIds.isEmpty()) {
                cards = defaultCardsByRole(effectiveRole);
            } else {
                Map<String, Map<String, Object>> defaultCardMap = defaultCardsByRole(effectiveRole).stream()
                        .collect(Collectors.toMap(card -> String.valueOf(card.get("id")), card -> card, (a, b) -> a, LinkedHashMap::new));
                List<Map<String, Object>> orderedCards = new ArrayList<>();
                for (String id : orderedIds) {
                    Map<String, Object> card = defaultCardMap.remove(id);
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
            @RequestBody(required = false) Map<String, Object> payload,
            @RequestParam(required = false) String role) {
        Long userId = currentUserId();
        String effectiveRole = role == null || role.isBlank() ? "PROJECT_MEMBER" : role;
        List<String> cardIds = extractCardIds(payload);

        if (cardIds.isEmpty()) {
            return Result.success(Map.of("success", false, "message", "cardIds 不能为空"));
        }

        User user = userMapper.selectById(userId);
        if (user == null) {
            throw new BusinessException(ResultCode.USER_NOT_FOUND, "用户不存在");
        }

        String updatedPreferences = mergeCardOrder(user.getPreferences(), effectiveRole, cardIds);
        user.setPreferences(updatedPreferences);
        userMapper.updateById(user);
        return Result.success(Map.of("success", true));
    }

    @GetMapping("/v1/workspaces/dashboard")
    @Operation(summary = "个性化仪表盘", description = "返回当前用户的仪表盘聚合数据")
    public Result<WorkspaceDashboardResponse> dashboard() {
        Long userId = currentUserId();

        long pendingTaskCount = taskMapper.selectCount(new LambdaQueryWrapper<Task>()
                .eq(Task::getAssigneeId, userId)
                .ne(Task::getStatus, 2));

        int unreadNotificationCount = notificationMapper.countUnreadByUserId(userId);

        // Only count approvals for projects the current user can approve (owns)
        List<Long> ownedProjectIds = getOwnedProjectIds(userId);
        long pendingApprovalCount = countApprovablePending(ownedProjectIds);

        long myDocumentCount = documentMapper.selectCount(new LambdaQueryWrapper<Document>()
                .eq(Document::getCreatorId, userId)
                .eq(Document::getDeleted, false));

        // Count subscribed projects (member or owner)
        List<Project> memberProjects = projectMapper.findByMemberId(userId);
        long subscribedProjectCount = memberProjects.stream()
                .map(Project::getId)
                .filter(id -> !ownedProjectIds.contains(id))
                .count() + ownedProjectIds.size();

        return Result.success(WorkspaceDashboardResponse.builder()
                .pendingTaskCount((int) pendingTaskCount)
                .unreadNotificationCount(unreadNotificationCount)
                .pendingApprovalCount((int) pendingApprovalCount)
                .subscribedProjectCount((int) subscribedProjectCount)
                .myDocumentCount((int) myDocumentCount)
                .build());
    }

    @GetMapping("/v1/workspaces/pending-actions")
    @Operation(summary = "待处理事项", description = "返回当前用户的待审批、分配任务、未读通知")
    public Result<PendingActionsResponse> pendingActions() {
        Long userId = currentUserId();

        // Only show approvals for projects the current user can approve (owns)
        List<Long> ownedProjectIds = getOwnedProjectIds(userId);
        List<ChangeRequest> approvals = findApprovablePending(ownedProjectIds, 10);

        List<Task> tasks = taskMapper.selectList(new LambdaQueryWrapper<Task>()
                .eq(Task::getAssigneeId, userId)
                .ne(Task::getStatus, 2)
                .orderByDesc(Task::getCreateTime)
                .last("LIMIT 10"));

        List<Notification> notifications = notificationMapper.findByUserId(userId)
                .stream().filter(n -> !Boolean.TRUE.equals(n.getIsRead()))
                .limit(10).collect(Collectors.toList());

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
        Long userId = currentUserId();

        List<Document> docs = documentAccessLogService.getRecentAccessedDocuments(userId, 10);

        // Fallback: if no access history yet, return recently updated documents
        if (docs.isEmpty()) {
            docs = documentMapper.selectList(new LambdaQueryWrapper<Document>()
                    .eq(Document::getCreatorId, userId)
                    .eq(Document::getDeleted, false)
                    .orderByDesc(Document::getUpdateTime)
                    .last("LIMIT 10"));
        }

        return Result.success(docs);
    }

    @GetMapping("/v1/workspaces/activity-stream")
    @Operation(summary = "活动流", description = "返回当前用户相关的最近活动")
    public Result<List<Notification>> activityStream() {
        Long userId = currentUserId();

        List<Notification> activities = notificationMapper.findByUserId(userId)
                .stream().limit(20).collect(Collectors.toList());

        return Result.success(activities);
    }

    @GetMapping("/v1/workspaces/my-change-requests")
    @Operation(summary = "我的变更请求聚合视图", description = "返回当前用户创建的或待当前用户审批的变更请求，支持分页")
    public Result<PageResult<MyChangeRequestsResponse>> myChangeRequests(
            @RequestParam(defaultValue = "1") Integer page,
            @RequestParam(defaultValue = "20") Integer pageSize) {
        Long userId = currentUserId();

        // 1. 我创建的变更请求 (creatorId = userId)
        LambdaQueryWrapper<ChangeRequest> createdWrapper = new LambdaQueryWrapper<ChangeRequest>()
                .eq(ChangeRequest::getCreatorId, userId)
                .eq(ChangeRequest::getDeleted, false)
                .orderByDesc(ChangeRequest::getCreateTime);

        List<ChangeRequest> createdByMe = changeRequestMapper.selectList(createdWrapper);

        // 2. 待我审批的变更请求
        // Find project IDs where the user is the owner (and therefore a project admin)
        List<Long> ownedProjectIds = getOwnedProjectIds(userId);

        List<ChangeRequest> pendingMyApproval = List.of();
        if (!ownedProjectIds.isEmpty()) {
            LambdaQueryWrapper<ChangeRequest> approvalWrapper = new LambdaQueryWrapper<ChangeRequest>()
                    .in(ChangeRequest::getProjectId, ownedProjectIds)
                    .eq(ChangeRequest::getStatus, "UNDER_REVIEW")
                    .eq(ChangeRequest::getDeleted, false)
                    .orderByDesc(ChangeRequest::getCreateTime);
            pendingMyApproval = changeRequestMapper.selectList(approvalWrapper);
        }

        // 3. Merge and deduplicate
        Map<Long, ChangeRequest> merged = new java.util.LinkedHashMap<>();
        for (ChangeRequest cr : createdByMe) {
            merged.put(cr.getId(), cr);
        }
        for (ChangeRequest cr : pendingMyApproval) {
            if (!merged.containsKey(cr.getId())) {
                merged.put(cr.getId(), cr);
            }
        }

        // 4. Batch resolve project names
        List<Long> allProjectIds = merged.values().stream()
                .map(ChangeRequest::getProjectId)
                .filter(Objects::nonNull)
                .distinct()
                .collect(Collectors.toList());
        Map<Long, String> projectNameMap = resolveProjectNames(allProjectIds);

        // 5. Determine relation and build response
        List<MyChangeRequestsResponse> allItems = new ArrayList<>();
        for (ChangeRequest cr : merged.values()) {
            String relation = "CREATED";
            // If this CR is in the pending approval set and was NOT created by me, mark as PENDING_APPROVAL
            // If created by me AND also pending my approval, show CREATED (user created it)
            boolean isPendingApproval = pendingMyApproval.stream()
                    .anyMatch(p -> p.getId().equals(cr.getId()));
            if (isPendingApproval && !userId.equals(cr.getCreatorId())) {
                relation = "PENDING_APPROVAL";
            }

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

        // 6. Sort by createTime descending
        allItems.sort((a, b) -> {
            if (a.getCreatedAt() == null && b.getCreatedAt() == null) return 0;
            if (a.getCreatedAt() == null) return 1;
            if (b.getCreatedAt() == null) return -1;
            return b.getCreatedAt().compareTo(a.getCreatedAt());
        });

        // 7. Manual pagination
        int total = allItems.size();
        int fromIndex = Math.min((page - 1) * pageSize, total);
        int toIndex = Math.min(fromIndex + pageSize, total);
        List<MyChangeRequestsResponse> pageList = allItems.subList(fromIndex, toIndex);

        return Result.success(PageResult.of(pageList, (long) total, page, pageSize));
    }

    @GetMapping("/v1/workspaces/subscription-feed")
    @Operation(summary = "订阅内容动态流", description = "返回当前用户订阅的项目和文档的最近活动动态，最多20条。" +
            "优先使用显式关注数据；当用户没有关注记录时，回退到项目成员关系。")
    public Result<List<SubscriptionFeedResponse>> subscriptionFeed() {
        Long userId = currentUserId();

        // 1. Read explicit follows first
        List<Long> followedProjectIds = subscriptionService.listFollowedTargetIds(userId, "PROJECT");

        // 2. Fallback: if no explicit follow records exist, use project membership
        //    This preserves backward compatibility for users who have not yet adopted explicit follows.
        List<Long> subscribedProjectIds;
        if (followedProjectIds.isEmpty()) {
            List<Project> memberProjects = projectMapper.findByMemberId(userId);
            subscribedProjectIds = memberProjects.stream()
                    .map(Project::getId)
                    .collect(Collectors.toList());
        } else {
            subscribedProjectIds = followedProjectIds;
        }

        if (subscribedProjectIds.isEmpty()) {
            return Result.success(List.of());
        }

        // 3. Get recent activities for subscribed projects
        LambdaQueryWrapper<ProjectActivity> activityWrapper = new LambdaQueryWrapper<ProjectActivity>()
                .in(ProjectActivity::getProjectId, subscribedProjectIds)
                .orderByDesc(ProjectActivity::getCreateTime)
                .last("LIMIT 20");
        List<ProjectActivity> activities = projectActivityMapper.selectList(activityWrapper);

        // 4. Batch resolve project names and actor names
        List<Long> projectIds = activities.stream()
                .map(ProjectActivity::getProjectId)
                .filter(Objects::nonNull)
                .distinct()
                .collect(Collectors.toList());
        Map<Long, String> projectNameMap = resolveProjectNames(projectIds);

        List<Long> actorIds = activities.stream()
                .map(ProjectActivity::getUserId)
                .filter(Objects::nonNull)
                .distinct()
                .collect(Collectors.toList());
        Map<Long, String> actorNameMap = resolveUserNames(actorIds);

        // 5. Build response
        List<SubscriptionFeedResponse> feed = activities.stream()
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

    /**
     * Resolve project IDs where the given user is the owner.
     */
    private List<Long> getOwnedProjectIds(Long userId) {
        return projectMapper.findByOwnerId(userId).stream()
                .map(Project::getId)
                .collect(Collectors.toList());
    }

    /**
     * Count pending-approval change requests scoped to the given project IDs.
     */
    private long countApprovablePending(List<Long> ownedProjectIds) {
        if (ownedProjectIds.isEmpty()) {
            return 0L;
        }
        return changeRequestMapper.selectCount(new LambdaQueryWrapper<ChangeRequest>()
                .in(ChangeRequest::getProjectId, ownedProjectIds)
                .eq(ChangeRequest::getStatus, "UNDER_REVIEW")
                .eq(ChangeRequest::getDeleted, false));
    }

    /**
     * Find pending-approval change requests scoped to the given project IDs,
     * ordered by creation time descending, limited to {@code limit} results.
     */
    private List<ChangeRequest> findApprovablePending(List<Long> ownedProjectIds, int limit) {
        if (ownedProjectIds.isEmpty()) {
            return List.of();
        }
        return changeRequestMapper.selectList(new LambdaQueryWrapper<ChangeRequest>()
                .in(ChangeRequest::getProjectId, ownedProjectIds)
                .eq(ChangeRequest::getStatus, "UNDER_REVIEW")
                .eq(ChangeRequest::getDeleted, false)
                .orderByDesc(ChangeRequest::getCreateTime)
                .last("LIMIT " + limit));
    }

    private Long currentUserId() {
        return SecurityUtils.getCurrentUserId()
                .orElseThrow(() -> new BusinessException(ResultCode.UNAUTHORIZED, "用户未登录"));
    }

    private List<Map<String, Object>> buildWorkspaceSummaries(Long userId) {
        User currentUser = userMapper.selectById(userId);
        if (currentUser == null) {
            throw new BusinessException(ResultCode.USER_NOT_FOUND, "用户不存在");
        }

        Long organizationId = currentUser.getOrganizationId();
        Organization organization = organizationId == null ? null : organizationMapper.selectById(organizationId);
        List<Project> memberProjects = projectMapper.findByMemberId(userId);
        List<Project> ownedProjects = projectMapper.findByOwnerId(userId);
        long membershipCount = projectMemberMapper.selectCount(new LambdaQueryWrapper<ProjectMember>()
                .eq(ProjectMember::getUserId, userId)
                .eq(ProjectMember::getDeleted, false));

        Set<Long> subscribedProjectIds = new LinkedHashSet<>();
        for (Project project : memberProjects) {
            if (project != null && project.getId() != null) {
                subscribedProjectIds.add(project.getId());
            }
        }
        for (Project project : ownedProjects) {
            if (project != null && project.getId() != null) {
                subscribedProjectIds.add(project.getId());
            }
        }

        Map<String, Object> workspace = new LinkedHashMap<>();
        workspace.put("id", organization != null ? organization.getId() : userId);
        workspace.put("name", organization != null && organization.getName() != null
                ? organization.getName()
                : "个人工作空间");
        workspace.put("code", organization != null && organization.getSlug() != null
                ? organization.getSlug()
                : "USER-" + userId);
        workspace.put("description", organization != null ? organization.getDescription() : "当前用户个人工作空间");
        workspace.put("status", "ACTIVE");
        workspace.put("organizationId", organizationId);
        workspace.put("projectCount", subscribedProjectIds.size());
        workspace.put("ownedProjectCount", ownedProjects.size());
        workspace.put("membershipCount", membershipCount);
        workspace.put("createdAt", formatTime(currentUser.getCreateTime()));
        workspace.put("updatedAt", formatTime(currentUser.getUpdateTime()));
        return List.of(workspace);
    }

    private String formatTime(java.time.LocalDateTime time) {
        return time != null ? time.format(FMT) : null;
    }

    private Map<Long, String> resolveProjectNames(List<Long> projectIds) {
        if (projectIds.isEmpty()) {
            return Map.of();
        }
        List<Project> projects = projectService.listByIds(projectIds);
        return projects.stream()
                .collect(Collectors.toMap(Project::getId, p -> p.getName() != null ? p.getName() : "未知项目", (a, b) -> a));
    }

    private Map<Long, String> resolveUserNames(List<Long> userIds) {
        if (userIds.isEmpty()) {
            return Map.of();
        }
        Map<Long, com.promanage.common.entity.User> users = userService.getByIds(userIds);
        return users.entrySet().stream()
                .collect(Collectors.toMap(
                        Map.Entry::getKey,
                        e -> e.getValue().getRealName() != null ? e.getValue().getRealName() : "未知用户",
                        (a, b) -> a));
    }

    @SuppressWarnings("unchecked")
    private String mergeCardOrder(String existingPreferences, String role, List<String> cardIds) {
        Map<String, Object> root = new LinkedHashMap<>();
        if (existingPreferences != null && !existingPreferences.isBlank()) {
            try {
                root = new com.fasterxml.jackson.databind.ObjectMapper().readValue(existingPreferences, Map.class);
            } catch (Exception ex) {
                log.warn("解析用户 preferences 失败，将覆盖旧值: {}", ex.getMessage());
            }
        }

        Map<String, Object> workspacePreferences;
        Object workspaceObj = root.get("workspace");
        if (workspaceObj instanceof Map<?, ?> workspaceMap) {
            workspacePreferences = new LinkedHashMap<>((Map<String, Object>) workspaceMap);
        } else {
            workspacePreferences = new LinkedHashMap<>();
        }

        workspacePreferences.put(role, cardIds);
        root.put("workspace", workspacePreferences);
        try {
            return new com.fasterxml.jackson.databind.ObjectMapper().writeValueAsString(root);
        } catch (Exception ex) {
            throw new BusinessException(ResultCode.OPERATION_FAILED, "保存个性化卡片失败");
        }
    }

    @SuppressWarnings("unchecked")
    private List<String> parseCardOrder(String preferences, String role) {
        try {
            Map<String, Object> root = new com.fasterxml.jackson.databind.ObjectMapper().readValue(preferences, Map.class);
            Object workspaceObj = root.get("workspace");
            if (!(workspaceObj instanceof Map<?, ?> workspaceMap)) {
                return List.of();
            }
            Object roleObj = workspaceMap.get(role);
            if (!(roleObj instanceof List<?> list)) {
                return List.of();
            }
            return list.stream().map(String::valueOf).collect(Collectors.toList());
        } catch (Exception ex) {
            log.warn("解析用户 preferences 失败: {}", ex.getMessage());
            return List.of();
        }
    }

    private List<String> extractCardIds(Map<String, Object> payload) {
        if (payload == null) {
            return List.of();
        }
        Object value = payload.get("cardIds");
        if (!(value instanceof List<?> list)) {
            return List.of();
        }
        return list.stream().filter(Objects::nonNull).map(String::valueOf).collect(Collectors.toList());
    }

    private List<Map<String, Object>> defaultCardsByRole(String role) {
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

    private Map<String, Object> card(String id, String title, String type, String componentName, String role, String size) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", id);
        m.put("title", title);
        m.put("type", type);
        m.put("componentName", componentName);
        m.put("role", role);
        m.put("size", size);
        return m;
    }

    private List<Map<String, Object>> populateCardConfigs(List<Map<String, Object>> cards, Long userId) {
        List<Map<String, Object>> populated = new ArrayList<>();
        for (Map<String, Object> card : cards) {
            Map<String, Object> cardCopy = new LinkedHashMap<>(card);
            Map<String, Object> config = getCardConfig(String.valueOf(card.get("id")), userId);
            if (config != null) {
                cardCopy.put("config", config);
            }
            populated.add(cardCopy);
        }
        return populated;
    }

    private Map<String, Object> getCardConfig(String cardId, Long userId) {
        Map<String, Object> config = new LinkedHashMap<>();
        if ("pm-projects".equals(cardId)) {
            List<Project> memberProjects = projectMapper.findByMemberId(userId);
            List<Project> ownedProjects = projectMapper.findByOwnerId(userId);
            Set<Long> visibleProjectIds = new java.util.HashSet<>();
            for (Project p : memberProjects) if (p != null) visibleProjectIds.add(p.getId());
            for (Project p : ownedProjects) if (p != null) visibleProjectIds.add(p.getId());

            List<Project> projects = visibleProjectIds.isEmpty() ? List.of() : projectMapper.selectList(
                    new LambdaQueryWrapper<Project>().in(Project::getId, visibleProjectIds).eq(Project::getDeleted, false)
            );
            long active = projects.stream().filter(p -> Objects.equals(p.getStatus(), 1)).count();
            config.put("value", String.format("%02d 活跃", active));
            config.put("desc", String.format("总项目数：%d 个", projects.size()));
        } else if ("pm-health".equals(cardId)) {
            List<Project> memberProjects = projectMapper.findByMemberId(userId);
            List<Project> ownedProjects = projectMapper.findByOwnerId(userId);
            Set<Long> visibleProjectIds = new java.util.HashSet<>();
            for (Project p : memberProjects) if (p != null) visibleProjectIds.add(p.getId());
            for (Project p : ownedProjects) if (p != null) visibleProjectIds.add(p.getId());

            List<Project> projects = visibleProjectIds.isEmpty() ? List.of() : projectMapper.selectList(
                    new LambdaQueryWrapper<Project>().in(Project::getId, visibleProjectIds).eq(Project::getDeleted, false)
            );
            double avgProgress = projects.stream()
                    .mapToInt(p -> p.getProgress() != null ? p.getProgress() : 0)
                    .average()
                    .orElse(0.0);
            config.put("value", String.format("%d%%", (int) Math.round(avgProgress)));
            config.put("desc", "运行状况稳定");
        } else if ("pm-changes".equals(cardId)) {
            long pending = changeRequestMapper.selectCount(new LambdaQueryWrapper<ChangeRequest>()
                    .eq(ChangeRequest::getDeleted, false)
                    .in(ChangeRequest::getStatus, List.of("SUBMITTED", "UNDER_REVIEW")));
            config.put("value", String.format("%02d 待决", pending));
            config.put("desc", "等待审批中");
        }
        return config.isEmpty() ? null : config;
    }
}
