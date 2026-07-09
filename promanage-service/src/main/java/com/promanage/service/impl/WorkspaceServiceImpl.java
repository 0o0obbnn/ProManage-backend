package com.promanage.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.promanage.common.entity.Organization;
import com.promanage.common.entity.User;
import com.promanage.common.exception.BusinessException;
import com.promanage.common.domain.ResultCode;
import com.promanage.service.IProjectService;
import com.promanage.service.ISubscriptionService;
import com.promanage.service.IUserService;
import com.promanage.service.IWorkspaceService;
import com.promanage.service.IDocumentAccessLogService;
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
import com.promanage.service.mapper.ProjectActivityMapper;
import com.promanage.service.mapper.ProjectMapper;
import com.promanage.service.mapper.ProjectMemberMapper;
import com.promanage.service.mapper.TaskMapper;
import com.promanage.service.mapper.UserMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 工作台聚合服务实现。
 * <p>
 * 承担原 WorkspaceController 中所有 MyBatis Mapper 数据访问逻辑；
 * 仅返回实体或简单聚合结构，HTTP 响应格式化由 Controller 完成。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class WorkspaceServiceImpl implements IWorkspaceService {

    private final TaskMapper taskMapper;
    private final NotificationMapper notificationMapper;
    private final ChangeRequestMapper changeRequestMapper;
    private final DocumentMapper documentMapper;
    private final ProjectActivityMapper projectActivityMapper;
    private final ProjectMapper projectMapper;
    private final ProjectMemberMapper projectMemberMapper;
    private final OrganizationMapper organizationMapper;
    private final UserMapper userMapper;

    // 已有 Service 间调用（Service-to-Service，符合分层）
    private final IProjectService projectService;
    private final IUserService userService;
    private final ISubscriptionService subscriptionService;
    private final IDocumentAccessLogService documentAccessLogService;

    private static final ObjectMapper JSON = new ObjectMapper();

    @Override
    public List<WorkspaceSummary> listWorkspaceSummaries(Long userId) {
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

        Set<Long> visibleProjectIds = new LinkedHashSet<>();
        for (Project project : memberProjects) {
            if (project != null && project.getId() != null) {
                visibleProjectIds.add(project.getId());
            }
        }
        for (Project project : ownedProjects) {
            if (project != null && project.getId() != null) {
                visibleProjectIds.add(project.getId());
            }
        }

        WorkspaceSummary summary = WorkspaceSummary.of(organization, userId,
                ownedProjects.size(), membershipCount, visibleProjectIds.size(),
                currentUser.getCreateTime(), currentUser.getUpdateTime());
        return List.of(summary);
    }

    @Override
    public String getUserPreferences(Long userId) {
        User user = userMapper.selectById(userId);
        return user == null ? null : user.getPreferences();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean saveCardOrder(Long userId, String role, List<String> cardIds) {
        User user = userMapper.selectById(userId);
        if (user == null) {
            throw new BusinessException(ResultCode.USER_NOT_FOUND, "用户不存在");
        }
        String updatedPreferences = mergeCardOrder(user.getPreferences(), role, cardIds);
        user.setPreferences(updatedPreferences);
        userMapper.updateById(user);
        return true;
    }

    @Override
    public DashboardData getDashboardData(Long userId) {
        long pendingTaskCount = taskMapper.selectCount(new LambdaQueryWrapper<Task>()
                .eq(Task::getAssigneeId, userId)
                .ne(Task::getStatus, 2));

        int unreadNotificationCount = notificationMapper.countUnreadByUserId(userId);

        List<Long> ownedProjectIds = getOwnedProjectIds(userId);
        long pendingApprovalCount = countApprovablePending(ownedProjectIds);

        long myDocumentCount = documentMapper.selectCount(new LambdaQueryWrapper<Document>()
                .eq(Document::getCreatorId, userId)
                .eq(Document::getDeleted, false));

        List<Project> memberProjects = projectMapper.findByMemberId(userId);
        long subscribedProjectCount = memberProjects.stream()
                .map(Project::getId)
                .filter(id -> !ownedProjectIds.contains(id))
                .count() + ownedProjectIds.size();

        return new DashboardData(
                (int) pendingTaskCount,
                unreadNotificationCount,
                (int) pendingApprovalCount,
                (int) subscribedProjectCount,
                (int) myDocumentCount
        );
    }

    @Override
    public List<Long> getOwnedProjectIds(Long userId) {
        return projectMapper.findByOwnerId(userId).stream()
                .map(Project::getId)
                .collect(Collectors.toList());
    }

    @Override
    public List<ChangeRequest> findApprovablePending(List<Long> ownedProjectIds, int limit) {
        if (ownedProjectIds == null || ownedProjectIds.isEmpty()) {
            return List.of();
        }
        return changeRequestMapper.selectList(new LambdaQueryWrapper<ChangeRequest>()
                .in(ChangeRequest::getProjectId, ownedProjectIds)
                .eq(ChangeRequest::getStatus, "UNDER_REVIEW")
                .eq(ChangeRequest::getDeleted, false)
                .orderByDesc(ChangeRequest::getCreateTime)
                .last("LIMIT " + limit));
    }

    @Override
    public List<Task> getAssignedTasks(Long userId, int limit) {
        return taskMapper.selectList(new LambdaQueryWrapper<Task>()
                .eq(Task::getAssigneeId, userId)
                .ne(Task::getStatus, 2)
                .orderByDesc(Task::getCreateTime)
                .last("LIMIT " + limit));
    }

    @Override
    public List<Notification> getUnreadNotifications(Long userId, int limit) {
        return notificationMapper.findByUserId(userId).stream()
                .filter(n -> !Boolean.TRUE.equals(n.getIsRead()))
                .limit(limit)
                .collect(Collectors.toList());
    }

    @Override
    public List<Notification> getActivityStream(Long userId, int limit) {
        return notificationMapper.findByUserId(userId).stream()
                .limit(limit)
                .collect(Collectors.toList());
    }

    @Override
    public List<ChangeRequest> getMyChangeRequests(Long userId) {
        // 1. 我创建的变更请求 (creatorId = userId)
        LambdaQueryWrapper<ChangeRequest> createdWrapper = new LambdaQueryWrapper<ChangeRequest>()
                .eq(ChangeRequest::getCreatorId, userId)
                .eq(ChangeRequest::getDeleted, false)
                .orderByDesc(ChangeRequest::getCreateTime);
        List<ChangeRequest> createdByMe = changeRequestMapper.selectList(createdWrapper);

        // 2. 待我审批的变更请求（用户作为 owner 的项目）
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

        // 3. Merge and deduplicate，保留创建顺序，确保 CREATED 与 PENDING_APPROVAL 的判定可用
        Map<Long, ChangeRequest> merged = new LinkedHashMap<>();
        for (ChangeRequest cr : createdByMe) {
            merged.put(cr.getId(), cr);
        }
        for (ChangeRequest cr : pendingMyApproval) {
            if (!merged.containsKey(cr.getId())) {
                merged.put(cr.getId(), cr);
            }
        }
        // 注意：调用方需借助待审批集合判定 relation，因此这里返回去重后的全量（创建+待审批）。
        return new ArrayList<>(merged.values());
    }

    @Override
    public List<ProjectActivity> getSubscriptionFeedActivities(Long userId) {
        // 1. Read explicit follows first
        List<Long> followedProjectIds = subscriptionService.listFollowedTargetIds(userId, "PROJECT");

        // 2. Fallback: 无显式关注时回退到项目成员关系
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
            return null;
        }

        // 3. 取订阅项目的最近活动
        LambdaQueryWrapper<ProjectActivity> activityWrapper = new LambdaQueryWrapper<ProjectActivity>()
                .in(ProjectActivity::getProjectId, subscribedProjectIds)
                .orderByDesc(ProjectActivity::getCreateTime)
                .last("LIMIT 20");
        return projectActivityMapper.selectList(activityWrapper);
    }

    @Override
    public Map<Long, String> resolveProjectNames(List<Long> projectIds) {
        if (projectIds == null || projectIds.isEmpty()) {
            return Map.of();
        }
        List<Project> projects = projectService.listByIds(projectIds);
        return projects.stream()
                .collect(Collectors.toMap(Project::getId,
                        p -> p.getName() != null ? p.getName() : "未知项目", (a, b) -> a));
    }

    @Override
    public Map<Long, String> resolveUserNames(List<Long> userIds) {
        if (userIds == null || userIds.isEmpty()) {
            return Map.of();
        }
        Map<Long, User> users = userService.getByIds(userIds);
        return users.entrySet().stream()
                .collect(Collectors.toMap(
                        Map.Entry::getKey,
                        e -> e.getValue().getRealName() != null ? e.getValue().getRealName() : "未知用户",
                        (a, b) -> a));
    }

    @Override
    public List<Document> getRecentDocuments(Long userId, int limit) {
        List<Document> docs = documentAccessLogService.getRecentAccessedDocuments(userId, limit);
        // Fallback: 无访问历史时回退到本人最近更新文档
        if (docs.isEmpty()) {
            docs = documentMapper.selectList(new LambdaQueryWrapper<Document>()
                    .eq(Document::getCreatorId, userId)
                    .eq(Document::getDeleted, false)
                    .orderByDesc(Document::getUpdateTime)
                    .last("LIMIT " + limit));
        }
        return docs;
    }

    @Override
    public Map<String, Object> getCardConfig(String cardId, Long userId) {
        Map<String, Object> config = new LinkedHashMap<>();
        if ("pm-projects".equals(cardId)) {
            List<Project> visibleProjects = getVisibleProjects(userId);
            long active = visibleProjects.stream().filter(p -> Objects.equals(p.getStatus(), 1)).count();
            config.put("value", String.format("%02d 活跃", active));
            config.put("desc", String.format("总项目数：%d 个", visibleProjects.size()));
        } else if ("pm-health".equals(cardId)) {
            List<Project> visibleProjects = getVisibleProjects(userId);
            double avgProgress = visibleProjects.stream()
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

    // ==================== 内部私有方法 ====================

    /**
     * 统计待审批变更请求数量。
     */
    private long countApprovablePending(List<Long> ownedProjectIds) {
        if (ownedProjectIds == null || ownedProjectIds.isEmpty()) {
            return 0L;
        }
        return changeRequestMapper.selectCount(new LambdaQueryWrapper<ChangeRequest>()
                .in(ChangeRequest::getProjectId, ownedProjectIds)
                .eq(ChangeRequest::getStatus, "UNDER_REVIEW")
                .eq(ChangeRequest::getDeleted, false));
    }

    /**
     * 当前用户可见项目（member + owner 去重，且未删除）。
     */
    private List<Project> getVisibleProjects(Long userId) {
        List<Project> memberProjects = projectMapper.findByMemberId(userId);
        List<Project> ownedProjects = projectMapper.findByOwnerId(userId);
        Set<Long> visibleProjectIds = new java.util.HashSet<>();
        for (Project p : memberProjects) {
            if (p != null) visibleProjectIds.add(p.getId());
        }
        for (Project p : ownedProjects) {
            if (p != null) visibleProjectIds.add(p.getId());
        }
        if (visibleProjectIds.isEmpty()) {
            return List.of();
        }
        return projectMapper.selectList(new LambdaQueryWrapper<Project>()
                .in(Project::getId, visibleProjectIds)
                .eq(Project::getDeleted, false));
    }

    /**
     * 合并用户已有 preferences JSON，写入 workspace.{role} = cardIds。
     */
    @SuppressWarnings("unchecked")
    private String mergeCardOrder(String existingPreferences, String role, List<String> cardIds) {
        Map<String, Object> root = new LinkedHashMap<>();
        if (existingPreferences != null && !existingPreferences.isBlank()) {
            try {
                root = JSON.readValue(existingPreferences, Map.class);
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
            return JSON.writeValueAsString(root);
        } catch (Exception ex) {
            throw new BusinessException(ResultCode.OPERATION_FAILED, "保存个性化卡片失败");
        }
    }
}
