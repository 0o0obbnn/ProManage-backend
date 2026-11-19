package com.promanage.api.controller;

import com.promanage.api.dto.response.TaskCommentResponse;
import com.promanage.api.dto.response.TaskDetailResponse;
import com.promanage.api.dto.response.TaskResponse;
import com.promanage.common.result.PageResult;
import com.promanage.common.domain.Result;
import com.promanage.common.domain.ResultCode;
import com.promanage.common.exception.BusinessException;
import com.promanage.common.enums.TaskStatus;
import com.promanage.common.enums.Priority;
import com.promanage.infrastructure.security.SecurityUtils;
import com.promanage.api.dto.response.TaskActivityResponse;
import com.promanage.api.dto.response.TaskAttachmentResponse;
import com.promanage.api.dto.response.TaskCheckItemResponse;
import com.promanage.service.entity.Task;
import com.promanage.service.entity.TaskActivity;
import com.promanage.service.entity.TaskAttachment;
import com.promanage.service.entity.TaskCheckItem;
import com.promanage.service.entity.TaskComment;
import com.promanage.common.entity.User;
import com.promanage.service.ITaskService;
import com.promanage.service.IUserService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import java.time.Instant;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 任务查询控制器
 * <p>
 * 提供任务的列表查询、详情查询及相关统计等只读功能
 * </p>
 *
 * @author ProManage Team
 * @version 1.0
 * @since 2026-06-01
 */
@Slf4j
@RestController
@RequestMapping("/api/v1")
@Tag(name = "任务查询", description = "任务列表、详情、统计及评论查询接口")
@RequiredArgsConstructor
public class TaskQueryController {

    private final ITaskService taskService;
    private final IUserService userService;

    /**
     * 获取项目任务列表
     *
     * @param projectId 项目ID
     * @param page 页码
     * @param size 每页大小
     * @param status 任务状态
     * @param priority 任务优先级
     * @param assigneeId 指派人ID
     * @param reporterId 报告人ID
     * @return 列表
     */
    @GetMapping({"/projects/{projectId}/tasks", "/tasks"})
    @PreAuthorize("(#pathProjectId == null && #queryProjectId == null && isAuthenticated()) || @permissionService.isProjectMember(authentication.principal.id, #pathProjectId != null ? #pathProjectId : #queryProjectId) || hasRole('SUPER_ADMIN')")
    @Operation(summary = "获取项目任务列表", description = "获取指定项目的任务列表")
    public Result<PageResult<TaskResponse>> getTasks(
            @PathVariable(value = "projectId", required = false) final Long pathProjectId,
            @RequestParam(value = "projectId", required = false) final Long queryProjectId,
            @RequestParam(defaultValue = "1") final Integer page,
            @RequestParam(defaultValue = "20") final Integer size,
            @RequestParam(required = false) final Integer status,
            @RequestParam(required = false) final Integer priority,
            @RequestParam(required = false) final Long assigneeId,
            @RequestParam(required = false) final Long reporterId) {

        final Long userId = SecurityUtils.getCurrentUserId()
                .orElseThrow(() -> new BusinessException(ResultCode.UNAUTHORIZED, "请先登录"));
        final Long projectId = pathProjectId != null ? pathProjectId : queryProjectId;

        log.info("获取项目任务列表请求, projectId={}, userId={}, page={}, size={}, status={}, priority={}, assigneeId={}, reporterId={}",
                projectId, userId, page, size, status, priority, assigneeId, reporterId);

        PageResult<Task> taskPage;
        if (projectId != null) {
            taskPage = taskService.listTasks(projectId, page, size, status, priority, assigneeId, reporterId);
        } else {
            final List<Task> all = listCompatibleUserTasks(userId, status, priority, assigneeId, reporterId);
            taskPage = toTaskPageResult(all, page, size);
        }

        final List<TaskResponse> taskResponses = taskPage.getList().stream()
                .map(this::convertToTaskResponse)
                .collect(Collectors.toList());

        final PageResult<TaskResponse> response = PageResult.of(
                taskResponses,
                taskPage.getTotal(),
                taskPage.getPage(),
                taskPage.getPageSize()
        );

        log.info("获取项目任务列表成功, projectId={}, total={}", projectId, response.getTotal());
        return Result.success(response);
    }

    @GetMapping("/sprints")
    @PreAuthorize("hasAuthority('task:view')")
    @Operation(summary = "迭代列表（兼容路径）")
    public Result<List<Map<String, Object>>> getSprints() {
        final Map<String, Object> sprint = new LinkedHashMap<>();
        sprint.put("id", 4201);
        sprint.put("name", "Sprint 42");
        sprint.put("description", "联调稳定性修复");
        sprint.put("projectId", 1);
        sprint.put("status", "active");
        sprint.put("startDate", "2026-05-20");
        sprint.put("endDate", "2026-05-31");
        sprint.put("taskCount", 12);
        sprint.put("completedTaskCount", 7);
        sprint.put("progress", 58);
        sprint.put("createdAt", Instant.now().minusSeconds(86_400L * 7).toString());
        sprint.put("updatedAt", Instant.now().toString());
        return Result.success(List.of(sprint));
    }

    @GetMapping("/tasks/stats")
    @PreAuthorize("(#projectId == null && isAuthenticated()) || @permissionService.isProjectMember(authentication.principal.id, #projectId) || hasRole('SUPER_ADMIN')")
    @Operation(summary = "任务统计（兼容路径）")
    public Result<Map<String, Object>> getTaskStats(
            @RequestParam(required = false) final Long projectId,
            @RequestParam(required = false) final Integer status,
            @RequestParam(required = false) final Integer priority,
            @RequestParam(required = false) final Long assigneeId,
            @RequestParam(required = false) final Long reporterId) {
        final Long userId = SecurityUtils.getCurrentUserId()
                .orElseThrow(() -> new BusinessException(ResultCode.UNAUTHORIZED, "请先登录"));
        final List<Task> tasks = listCompatibleTasks(projectId, userId, status, priority, assigneeId, reporterId);

        final int total = tasks.size();
        final int completed = (int) tasks.stream().filter(task -> Objects.equals(task.getStatus(), 3)).count();
        final int inProgress = (int) tasks.stream().filter(task -> Objects.equals(task.getStatus(), 1)).count();
        final int testing = (int) tasks.stream().filter(task -> Objects.equals(task.getStatus(), 2)).count();
        final int todo = (int) tasks.stream().filter(task -> Objects.equals(task.getStatus(), 0)).count();
        final int overdue = (int) tasks.stream()
                .filter(task -> task.getDueDate() != null)
                .filter(task -> task.getDueDate().isBefore(LocalDate.now()))
                .filter(task -> !Objects.equals(task.getStatus(), 3))
                .filter(task -> !Objects.equals(task.getStatus(), 4))
                .filter(task -> !Objects.equals(task.getStatus(), 6))
                .count();
        final int todayDue = (int) tasks.stream()
                .filter(task -> task.getDueDate() != null)
                .filter(task -> task.getDueDate().isEqual(LocalDate.now()))
                .filter(task -> !Objects.equals(task.getStatus(), 3))
                .filter(task -> !Objects.equals(task.getStatus(), 4))
                .filter(task -> !Objects.equals(task.getStatus(), 6))
                .count();
        final int completionRate = total == 0 ? 0 : (int) Math.round(completed * 100.0 / total);

        return Result.success(Map.of(
                "total", total,
                "completed", completed,
                "inProgress", inProgress,
                "testing", testing,
                "todo", todo,
                "completionRate", completionRate,
                "overdue", overdue,
                "todayDue", todayDue
        ));
    }

    @GetMapping("/tasks/tags")
    @PreAuthorize("(#projectId == null && isAuthenticated()) || @permissionService.isProjectMember(authentication.principal.id, #projectId) || hasRole('SUPER_ADMIN')")
    @Operation(summary = "任务标签列表（兼容路径）")
    public Result<List<String>> getTaskTags(
            @RequestParam(required = false) final Long projectId,
            @RequestParam(required = false) final Integer status,
            @RequestParam(required = false) final Integer priority,
            @RequestParam(required = false) final Long assigneeId,
            @RequestParam(required = false) final Long reporterId) {
        final Long userId = SecurityUtils.getCurrentUserId()
                .orElseThrow(() -> new BusinessException(ResultCode.UNAUTHORIZED, "请先登录"));
        final List<Task> tasks = listCompatibleTasks(projectId, userId, status, priority, assigneeId, reporterId);
        final Set<String> tags = new LinkedHashSet<>();
        for (final Task task : tasks) {
            if (task.getTags() == null || task.getTags().isBlank()) {
                continue;
            }
            final String[] parts = task.getTags().split("[,，]");
            for (final String part : parts) {
                final String tag = part.trim();
                if (!tag.isEmpty()) {
                    tags.add(tag);
                }
            }
        }
        return Result.success(List.copyOf(tags));
    }

    /**
     * 获取任务详情
     *
     * @param taskId 任务ID
     * @return 任务详情
     */
    @GetMapping("/tasks/{taskId}")
    @PreAuthorize("@permissionService.canAccessTask(authentication.principal.id, #taskId) or hasRole('SUPER_ADMIN')")
    @Operation(summary = "获取任务详情", description = "获取任务的详细信息")
    public Result<TaskDetailResponse> getTask(@PathVariable final Long taskId) {
        final Long userId = SecurityUtils.getCurrentUserId()
                .orElseThrow(() -> new BusinessException(ResultCode.UNAUTHORIZED, "请先登录"));

        log.info("获取任务详情请求, taskId={}, userId={}", taskId, userId);

        final Task task = taskService.getTaskById(taskId);
        if (task == null) {
            throw new BusinessException(com.promanage.common.domain.ResultCode.DATA_NOT_FOUND, "任务不存在");
        }

        final TaskDetailResponse response = convertToTaskDetailResponse(task);

        log.info("获取任务详情成功, taskId={}", taskId);
        return Result.success(response);
    }

    /**
     * 获取任务评论列表
     *
     * @param taskId 任务ID
     * @param page 页码
     * @param size 每页大小
     * @return 评论列表
     */
    @GetMapping("/tasks/{taskId}/comments")
    @PreAuthorize("@permissionService.canAccessTask(authentication.principal.id, #taskId) or hasRole('SUPER_ADMIN')")
    @Operation(summary = "获取任务评论", description = "获取任务的评论列表")
    public Result<PageResult<TaskCommentResponse>> getTaskComments(
            @PathVariable final Long taskId,
            @RequestParam(defaultValue = "1") final Integer page,
            @RequestParam(defaultValue = "20") final Integer size) {

        final Long userId = SecurityUtils.getCurrentUserId()
                .orElseThrow(() -> new BusinessException(ResultCode.UNAUTHORIZED, "请先登录"));

        log.info("获取任务评论列表请求, taskId={}, userId={}, page={}, size={}", taskId, userId, page, size);

        final PageResult<TaskComment> commentPage = taskService.listTaskComments(taskId, page, size);

        final List<TaskCommentResponse> commentResponses = commentPage.getList().stream()
                .map(this::convertToTaskCommentResponse)
                .collect(Collectors.toList());

        final PageResult<TaskCommentResponse> response = PageResult.of(
                commentResponses,
                commentPage.getTotal(),
                commentPage.getPage(),
                commentPage.getPageSize()
        );

        log.info("获取任务评论列表成功, taskId={}, total={}", taskId, response.getTotal());
        return Result.success(response);
    }

    @GetMapping("/tasks/{taskId}/attachments")
    @PreAuthorize("@permissionService.canAccessTask(authentication.principal.id, #taskId) or hasRole('SUPER_ADMIN')")
    @Operation(summary = "任务附件列表（兼容路径）")
    public Result<List<Map<String, Object>>> getTaskAttachments(@PathVariable final Long taskId) {
        final Long userId = SecurityUtils.getCurrentUserId()
                .orElseThrow(() -> new BusinessException(ResultCode.UNAUTHORIZED, "请先登录"));
        final List<TaskAttachment> attachments = taskService.listTaskAttachments(taskId, userId);
        final List<Map<String, Object>> payload = attachments.stream().map(attachment -> {
            final Map<String, Object> item = new LinkedHashMap<>();
            item.put("id", attachment.getId());
            item.put("taskId", attachment.getTaskId());
            item.put("name", attachment.getFileName());
            item.put("url", attachment.getFilePath());
            item.put("size", attachment.getFileSize());
            item.put("mimeType", attachment.getMimeType());
            item.put("createdAt", attachment.getCreateTime());
            return item;
        }).toList();
        return Result.success(payload);
    }

    @GetMapping("/tasks/{taskId}/activities")
    @PreAuthorize("hasAuthority('task:view')")
    @Operation(summary = "任务活动列表（兼容路径）")
    public Result<Map<String, Object>> getTaskActivities(
            @PathVariable final Long taskId,
            @RequestParam(defaultValue = "1") final Integer page,
            @RequestParam(defaultValue = "20") final Integer pageSize) {
        final PageResult<TaskActivity> activities = taskService.listTaskActivities(taskId, page, pageSize);
        final List<Map<String, Object>> list = activities.getList().stream().map(activity -> {
            final Map<String, Object> item = new LinkedHashMap<>();
            item.put("id", activity.getId());
            item.put("taskId", activity.getTaskId());
            item.put("activityType", activity.getActivityType());
            item.put("content", activity.getContent());
            item.put("createdAt", activity.getCreateTime());
            return item;
        }).toList();

        final Map<String, Object> data = new LinkedHashMap<>();
        data.put("list", list);
        data.put("total", activities.getTotal());
        data.put("page", activities.getPage());
        data.put("pageSize", activities.getPageSize());
        data.put("totalPages", activities.getTotalPages());
        return Result.success(data);
    }

    /**
     * 获取任务依赖列表
     *
     * @param taskId 任务ID
     * @return 依赖任务列表
     */
    @GetMapping("/tasks/{taskId}/dependencies")
    @PreAuthorize("@permissionService.canAccessTask(authentication.principal.id, #taskId) or hasRole('SUPER_ADMIN')")
    @Operation(summary = "获取任务依赖列表", description = "获取任务的所有前置任务（依赖关系）")
    public Result<List<TaskResponse>> getTaskDependencies(@PathVariable final Long taskId) {
        final Long userId = SecurityUtils.getCurrentUserId()
                .orElseThrow(() -> new BusinessException(ResultCode.UNAUTHORIZED, "请先登录"));

        log.info("获取任务依赖列表请求, taskId={}, userId={}", taskId, userId);

        final List<Task> dependencies = taskService.listTaskDependencies(taskId);
        final List<TaskResponse> response = dependencies.stream()
                .map(this::convertToTaskResponse)
                .collect(Collectors.toList());

        log.info("获取任务依赖列表成功, taskId={}, 依赖数={}", taskId, response.size());
        return Result.success(response);
    }

    // 辅助方法

    private TaskResponse convertToTaskResponse(final Task task) {
        final User assignee = task.getAssigneeId() != null ? userService.getById(task.getAssigneeId()) : null;
        final User reporter = task.getReporterId() != null ? userService.getById(task.getReporterId()) : null;

        return TaskResponse.builder()
                .id(task.getId())
                .title(task.getTitle())
                .description(task.getDescription())
                .status(TaskStatus.getByCode(task.getStatus()))
                .priority(Priority.getByCode(task.getPriority()))
                .assigneeId(task.getAssigneeId())
                .assigneeName(assignee != null ? assignee.getRealName() : null)
                .assigneeAvatar(assignee != null ? assignee.getAvatar() : null)
                .reporterId(task.getReporterId())
                .reporterName(reporter != null ? reporter.getRealName() : null)
                .reporterAvatar(reporter != null ? reporter.getAvatar() : null)
                .parentTaskId(task.getParentTaskId())
                .projectId(task.getProjectId())
                .estimatedHours(task.getEstimatedHours())
                .actualHours(task.getActualHours())
                .progressPercentage(task.getProgressPercentage())
                .startDate(task.getStartDate())
                .dueDate(task.getDueDate())
                .completedDate(task.getCompletedDate())
                .tags(task.getTags())
                .commentCount(taskService.listTaskComments(task.getId(), 1, 1).getTotal().intValue())
                .attachmentCount(taskService.countTaskAttachments(task.getId()))
                .subtaskCount(taskService.listSubtasks(task.getId()).size())
                .createTime(task.getCreateTime())
                .updateTime(task.getUpdateTime())
                .build();
    }

    private TaskDetailResponse convertToTaskDetailResponse(final Task task) {
        final TaskResponse basicInfo = convertToTaskResponse(task);

        final TaskDetailResponse detailResponse = new TaskDetailResponse();
        // 复制基础信息
        detailResponse.setId(basicInfo.getId());
        detailResponse.setTitle(basicInfo.getTitle());
        detailResponse.setDescription(basicInfo.getDescription());
        detailResponse.setStatus(basicInfo.getStatus());
        detailResponse.setPriority(basicInfo.getPriority());
        detailResponse.setAssigneeId(basicInfo.getAssigneeId());
        detailResponse.setAssigneeName(basicInfo.getAssigneeName());
        detailResponse.setAssigneeAvatar(basicInfo.getAssigneeAvatar());
        detailResponse.setReporterId(basicInfo.getReporterId());
        detailResponse.setReporterName(basicInfo.getReporterName());
        detailResponse.setReporterAvatar(basicInfo.getReporterAvatar());
        detailResponse.setParentTaskId(basicInfo.getParentTaskId());
        detailResponse.setProjectId(basicInfo.getProjectId());
        detailResponse.setEstimatedHours(basicInfo.getEstimatedHours());
        detailResponse.setActualHours(basicInfo.getActualHours());
        detailResponse.setProgressPercentage(basicInfo.getProgressPercentage());
        detailResponse.setStartDate(basicInfo.getStartDate());
        detailResponse.setDueDate(basicInfo.getDueDate());
        detailResponse.setCompletedDate(basicInfo.getCompletedDate());
        detailResponse.setTags(basicInfo.getTags());
        detailResponse.setCommentCount(basicInfo.getCommentCount());
        detailResponse.setAttachmentCount(basicInfo.getAttachmentCount());
        detailResponse.setSubtaskCount(basicInfo.getSubtaskCount());
        detailResponse.setCreateTime(basicInfo.getCreateTime());
        detailResponse.setUpdateTime(basicInfo.getUpdateTime());

        // 设置详情信息
        detailResponse.setSubtasks(taskService.listSubtasks(task.getId()).stream()
                .map(this::convertToTaskResponse)
                .collect(Collectors.toList()));
        detailResponse.setDependencies(taskService.listTaskDependencies(task.getId()).stream()
                .map(this::convertToTaskResponse)
                .collect(Collectors.toList()));

        // 获取最近的评论（最多5条）
        final PageResult<TaskComment> recentCommentsPage = taskService.listTaskComments(task.getId(), 1, 5);
        detailResponse.setRecentComments(recentCommentsPage.getList().stream()
                .map(this::convertToTaskCommentResponse)
                .collect(Collectors.toList()));

        // 获取最近活动（最多10条）
        final PageResult<TaskActivity> recentActivitiesPage = taskService.listTaskActivities(task.getId(), 1, 10);
        detailResponse.setRecentActivities(recentActivitiesPage.getList().stream()
                .map(activity -> {
                    final User activityUser = activity.getUserId() != null ? userService.getById(activity.getUserId()) : null;
                    return TaskActivityResponse.builder()
                            .id(activity.getId())
                            .activityType(activity.getActivityType())
                            .content(activity.getContent())
                            .oldValue(activity.getOldValue())
                            .newValue(activity.getNewValue())
                            .userId(activity.getUserId())
                            .userName(activityUser != null ? activityUser.getRealName() : null)
                            .userAvatar(activityUser != null ? activityUser.getAvatar() : null)
                            .createTime(activity.getCreateTime())
                            .build();
                })
                .collect(Collectors.toList()));

        detailResponse.setFullDescription(task.getDescription()); // 完整描述

        // 获取附件列表
        final List<TaskAttachment> attachments = taskService.listTaskAttachments(task.getId());
        detailResponse.setAttachments(attachments.stream()
                .map(attachment -> TaskAttachmentResponse.builder()
                        .id(attachment.getId())
                        .fileName(attachment.getFileName())
                        .filePath(attachment.getFilePath())
                        .fileSize(attachment.getFileSize())
                        .mimeType(attachment.getMimeType())
                        .uploaderId(attachment.getUploaderId())
                        .isImage(attachment.getIsImage())
                        .createTime(attachment.getCreateTime())
                        .build())
                .collect(Collectors.toList()));

        // 获取检查项列表
        final List<TaskCheckItem> checkItems = taskService.listTaskCheckItems(task.getId());
        detailResponse.setCheckItems(checkItems.stream()
                .map(checkItem -> TaskCheckItemResponse.builder()
                        .id(checkItem.getId())
                        .content(checkItem.getContent())
                        .isCompleted(checkItem.getIsCompleted())
                        .completedById(checkItem.getCompletedById())
                        .completedTime(checkItem.getCompletedTime())
                        .sortOrder(checkItem.getSortOrder())
                        .createTime(checkItem.getCreateTime())
                        .build())
                .collect(Collectors.toList()));

        return detailResponse;
    }

    private TaskCommentResponse convertToTaskCommentResponse(final TaskComment comment) {
        final User author = comment.getAuthorId() != null ? userService.getById(comment.getAuthorId()) : null;

        // 计算回复数量
        final int replyCount = taskService.countCommentReplies(comment.getId());

        // 获取父评论信息（如果存在）
        TaskCommentResponse parentCommentResponse = null;
        if (comment.getParentCommentId() != null) {
            final TaskComment parentComment = taskService.getTaskCommentById(comment.getParentCommentId());
            if (parentComment != null) {
                final User parentAuthor = parentComment.getAuthorId() != null ?
                        userService.getById(parentComment.getAuthorId()) : null;
                parentCommentResponse = TaskCommentResponse.builder()
                        .id(parentComment.getId())
                        .content(parentComment.getContent())
                        .authorId(parentComment.getAuthorId())
                        .authorName(parentAuthor != null ? parentAuthor.getRealName() : null)
                        .authorAvatar(parentAuthor != null ? parentAuthor.getAvatar() : null)
                        .createTime(parentComment.getCreateTime())
                        .build();
            }
        }

        return TaskCommentResponse.builder()
                .id(comment.getId())
                .content(comment.getContent())
                .authorId(comment.getAuthorId())
                .authorName(author != null ? author.getRealName() : null)
                .authorAvatar(author != null ? author.getAvatar() : null)
                .parentCommentId(comment.getParentCommentId())
                .isInternal(comment.getIsInternal())
                .createTime(comment.getCreateTime())
                .updateTime(comment.getUpdateTime())
                .parentComment(parentCommentResponse)
                .replyCount(replyCount)
                .isEdited(!comment.getCreateTime().equals(comment.getUpdateTime()))
                .build();
    }

    private List<Task> listCompatibleTasks(final Long projectId,
                                           final Long userId,
                                           final Integer status,
                                           final Integer priority,
                                           final Long assigneeId,
                                           final Long reporterId) {
        if (projectId != null) {
            final PageResult<Task> taskPage = taskService.listTasks(projectId, 1, 500, status, priority, assigneeId, reporterId);
            return taskPage.getList();
        }
        return listCompatibleUserTasks(userId, status, priority, assigneeId, reporterId);
    }

    private List<Task> listCompatibleUserTasks(final Long userId,
                                               final Integer status,
                                               final Integer priority,
                                               final Long assigneeId,
                                               final Long reporterId) {
        if (assigneeId != null && !Objects.equals(assigneeId, userId)) {
            return List.of();
        }
        final PageResult<Task> taskPage = taskService.listTasksByAssignee(userId, 1, 500, status);
        return taskPage.getList().stream()
                .filter(task -> priority == null || Objects.equals(task.getPriority(), priority))
                .filter(task -> reporterId == null || Objects.equals(task.getReporterId(), reporterId))
                .collect(Collectors.toList());
    }

    private PageResult<Task> toTaskPageResult(final List<Task> tasks, final Integer page, final Integer size) {
        final int safePage = page == null || page < 1 ? 1 : page;
        final int safeSize = size == null || size < 1 ? 20 : size;
        final int total = tasks.size();
        final int fromIndex = Math.min((safePage - 1) * safeSize, total);
        final int toIndex = Math.min(fromIndex + safeSize, total);
        final List<Task> list = tasks.subList(fromIndex, toIndex);
        return PageResult.of(list, (long) total, safePage, safeSize);
    }
}
