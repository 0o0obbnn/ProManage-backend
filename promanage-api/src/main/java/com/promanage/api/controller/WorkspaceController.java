package com.promanage.api.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.promanage.api.dto.response.MyChangeRequestsResponse;
import com.promanage.api.dto.response.PendingActionsResponse;
import com.promanage.api.dto.response.PendingActionsResponse.PendingItem;
import com.promanage.api.dto.response.SubscriptionFeedResponse;
import com.promanage.api.dto.response.WorkspaceDashboardResponse;
import com.promanage.common.domain.Result;
import com.promanage.common.result.PageResult;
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
import com.promanage.service.service.IDocumentAccessLogService;
import com.promanage.service.service.ISubscriptionService;
import com.promanage.service.service.IUserService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

@Slf4j
@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
@Tag(name = "工作台", description = "个人工作台聚合接口")
public class WorkspaceController {

    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final TaskMapper taskMapper;
    private final NotificationMapper notificationMapper;
    private final ChangeRequestMapper changeRequestMapper;
    private final DocumentMapper documentMapper;
    private final IDocumentAccessLogService documentAccessLogService;
    private final ProjectActivityMapper projectActivityMapper;
    private final ProjectMapper projectMapper;
    private final IProjectService projectService;
    private final IUserService userService;
    private final ISubscriptionService subscriptionService;

    @GetMapping("/workspace/dashboard")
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

    @GetMapping("/workspace/pending-actions")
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

    @GetMapping("/workspace/recent-documents")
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

    @GetMapping("/workspace/activity-stream")
    @Operation(summary = "活动流", description = "返回当前用户相关的最近活动")
    public Result<List<Notification>> activityStream() {
        Long userId = currentUserId();

        List<Notification> activities = notificationMapper.findByUserId(userId)
                .stream().limit(20).collect(Collectors.toList());

        return Result.success(activities);
    }

    @GetMapping("/workspace/my-change-requests")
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

    @GetMapping("/workspace/subscription-feed")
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
                .orElseThrow(() -> new com.promanage.common.exception.BusinessException(
                        com.promanage.common.domain.ResultCode.UNAUTHORIZED, "用户未登录"));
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
}
