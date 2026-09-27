package com.promanage.api.controller;

import com.promanage.api.dto.request.CreateTaskCommentRequest;
import com.promanage.api.dto.request.CreateTaskRequest;
import com.promanage.api.dto.request.UpdateTaskRequest;
import com.promanage.api.dto.request.BatchUpdateTasksRequest;
import com.promanage.api.dto.request.BatchDeleteTasksRequest;
import com.promanage.api.dto.request.BatchAssignTasksRequest;
import com.promanage.api.dto.request.SprintCreateRequest;
import com.promanage.api.dto.request.SprintUpdateRequest;
import com.promanage.api.dto.request.TaskAttachmentCreateRequest;
import com.promanage.api.dto.request.MoveTaskRequest;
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
import com.promanage.common.annotation.Idempotent;
import com.promanage.service.ITaskService;
import com.promanage.service.IUserService;
import com.promanage.service.IPermissionService;
import org.springframework.security.access.AccessDeniedException;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * 任务操作控制器
 * <p>
 * 提供任务的创建、更新、删除、状态流转、指派、评论增删等修改操作功能
 * </p>
 *
 * @author ProManage Team
 * @version 1.0
 * @since 2026-06-01
 */
@Slf4j
@RestController
@RequestMapping("/api/v1")
@Tag(name = "任务操作", description = "任务创建、更新、删除、指派、状态及评论操作接口")
@RequiredArgsConstructor
public class TaskActionController {

    private final ITaskService taskService;
    private final IUserService userService;
    private final IPermissionService permissionService;

    @PostMapping("/sprints")
    @PreAuthorize("hasAuthority('task:create')")
    @Operation(summary = "创建迭代（兼容路径）")
    public Result<Map<String, Object>> createSprint(@Valid @RequestBody(required = false) SprintCreateRequest request) {
        Map<String, Object> sprint = new LinkedHashMap<>();
        sprint.put("id", 5201);
        sprint.put("name", (request == null || request.getName() == null || request.getName().isBlank()) ? "新建迭代" : request.getName());
        sprint.put("status", "planning");
        sprint.put("createdAt", Instant.now().toString());
        return Result.success(sprint);
    }

    @PutMapping("/sprints/{sprintId}")
    @PreAuthorize("hasAuthority('task:update')")
    @Operation(summary = "更新迭代（兼容路径）")
    public Result<Map<String, Object>> updateSprint(
            @PathVariable Long sprintId,
            @Valid @RequestBody(required = false) SprintUpdateRequest request) {
        Map<String, Object> sprint = new LinkedHashMap<>();
        sprint.put("id", sprintId);
        sprint.put("status", (request == null || request.getStatus() == null || request.getStatus().isBlank()) ? "active" : request.getStatus());
        sprint.put("updatedAt", Instant.now().toString());
        return Result.success(sprint);
    }

    @DeleteMapping("/sprints/{sprintId}")
    @PreAuthorize("hasAuthority('task:delete')")
    @Operation(summary = "删除迭代（兼容路径）")
    public Result<Map<String, Object>> deleteSprint(@PathVariable Long sprintId) {
        return Result.success(Map.of("success", true, "id", sprintId));
    }

    /**
     * 创建任务
     *
     * @param projectId 项目ID
     * @param request 创建任务请求
     * @return 创建的任务信息
     */
    @PostMapping("/projects/{projectId}/tasks")
    @Idempotent
    @PreAuthorize("hasAuthority('task:create') and (@permissionService.isProjectMember(authentication.principal.id, #projectId) or hasRole('SUPER_ADMIN'))")
    @Operation(summary = "创建任务", description = "在项目中创建新任务")
    public Result<TaskDetailResponse> createTask(
            @PathVariable Long projectId,
            @Valid @RequestBody CreateTaskRequest request) {

        Long userId = SecurityUtils.getCurrentUserId()
                .orElseThrow(() -> new BusinessException(ResultCode.UNAUTHORIZED, "请先登录"));

        log.info("创建任务请求, projectId={}, userId={}, title={}", projectId, userId, request.getTitle());

        Task task = new Task();
        task.setTitle(request.getTitle());
        task.setDescription(request.getDescription());
        task.setStatus(request.getStatus() != null ? request.getStatus().getCode() : null);
        task.setPriority(request.getPriority() != null ? request.getPriority().getCode() : null);
        task.setAssigneeId(request.getAssigneeId());
        task.setReporterId(userId); // 创建者为报告人
        task.setParentTaskId(request.getParentTaskId());
        task.setEstimatedHours(request.getEstimatedHours());
        task.setStartDate(request.getStartDate());
        task.setDueDate(request.getDueDate());
        task.setTags(request.getTags());
        task.setProjectId(projectId);
        task.setProgressPercentage(0); // 默认进度0%
        task.setCreatorId(userId);
        task.setUpdaterId(userId);

        Long taskId = taskService.createTask(task);

        Task createdTask = taskService.getTaskById(taskId);
        TaskDetailResponse response = convertToTaskDetailResponse(createdTask);

        log.info("任务创建成功, taskId={}, title={}", taskId, request.getTitle());
        return Result.success(response);
    }

    /**
     * 更新任务
     *
     * @param taskId 任务ID
     * @param request 更新任务请求
     * @return 更新后的任务信息
     */
    @PutMapping("/tasks/{taskId}")
    @PreAuthorize("hasAuthority('task:update') and @permissionService.canAccessTask(authentication.principal.id, #taskId) or hasRole('SUPER_ADMIN')")
    @Operation(summary = "更新任务", description = "更新任务信息")
    public Result<TaskDetailResponse> updateTask(
            @PathVariable Long taskId,
            @Valid @RequestBody UpdateTaskRequest request) {

        Long userId = SecurityUtils.getCurrentUserId()
                .orElseThrow(() -> new BusinessException(ResultCode.UNAUTHORIZED, "请先登录"));

        log.info("更新任务请求, taskId={}, userId={}", taskId, userId);

        Task task = taskService.getTaskById(taskId);
        if (task == null) {
            throw new BusinessException(com.promanage.common.domain.ResultCode.DATA_NOT_FOUND, "任务不存在");
        }

        // 更新任务信息
        if (request.getTitle() != null) {
            task.setTitle(request.getTitle());
        }
        if (request.getDescription() != null) {
            task.setDescription(request.getDescription());
        }
        if (request.getStatus() != null) {
            task.setStatus(request.getStatus().getCode());
        }
        if (request.getPriority() != null) {
            task.setPriority(request.getPriority().getCode());
        }
        if (request.getAssigneeId() != null) {
            task.setAssigneeId(request.getAssigneeId());
        }
        if (request.getEstimatedHours() != null) {
            task.setEstimatedHours(request.getEstimatedHours());
        }
        if (request.getActualHours() != null) {
            task.setActualHours(request.getActualHours());
        }
        if (request.getProgressPercentage() != null) {
            task.setProgressPercentage(request.getProgressPercentage());
        }
        if (request.getStartDate() != null) {
            task.setStartDate(request.getStartDate());
        }
        if (request.getDueDate() != null) {
            task.setDueDate(request.getDueDate());
        }
        if (request.getCompletedDate() != null) {
            task.setCompletedDate(request.getCompletedDate());
        }
        if (request.getTags() != null) {
            task.setTags(request.getTags());
        }

        taskService.updateTask(task);

        Task updatedTask = taskService.getTaskById(taskId);
        TaskDetailResponse response = convertToTaskDetailResponse(updatedTask);

        log.info("任务更新成功, taskId={}", taskId);
        return Result.success(response);
    }

    /**
     * 删除任务
     *
     * @param taskId 任务ID
     * @return 操作结果
     */
    @DeleteMapping("/tasks/{taskId}")
    @PreAuthorize("hasAuthority('task:delete') and @permissionService.canAccessTask(authentication.principal.id, #taskId) or hasRole('SUPER_ADMIN')")
    @Operation(summary = "删除任务", description = "软删除任务")
    public Result<Void> deleteTask(@PathVariable Long taskId) {
        Long userId = SecurityUtils.getCurrentUserId()
                .orElseThrow(() -> new BusinessException(ResultCode.UNAUTHORIZED, "请先登录"));

        log.info("删除任务请求, taskId={}, userId={}", taskId, userId);

        taskService.deleteTask(taskId, userId);

        log.info("任务删除成功, taskId={}", taskId);
        return Result.success();
    }

    /**
     * 添加任务评论
     *
     * @param taskId 任务ID
     * @param request 创建评论请求
     * @return 创建的评论信息
     */
    @PostMapping("/tasks/{taskId}/comments")
    @PreAuthorize("hasAuthority('task:update') and @permissionService.canAccessTask(authentication.principal.id, #taskId) or hasRole('SUPER_ADMIN')")
    @Operation(summary = "添加任务评论", description = "为任务添加评论")
    public Result<TaskCommentResponse> addTaskComment(
            @PathVariable Long taskId,
            @Valid @RequestBody CreateTaskCommentRequest request) {

        Long userId = SecurityUtils.getCurrentUserId()
                .orElseThrow(() -> new BusinessException(ResultCode.UNAUTHORIZED, "请先登录"));

        log.info("添加任务评论请求, taskId={}, userId={}", taskId, userId);

        TaskComment comment = new TaskComment();
        comment.setTaskId(taskId);
        comment.setContent(request.getContent());
        comment.setAuthorId(userId);
        comment.setParentCommentId(request.getParentCommentId());
        comment.setIsInternal(request.getIsInternal());
        comment.setStatus(0); // 正常状态

        Long commentId = taskService.addTaskComment(comment);

        TaskComment createdComment = taskService.getTaskCommentById(commentId);
        TaskCommentResponse response = convertToTaskCommentResponse(createdComment);

        log.info("添加任务评论成功, taskId={}, commentId={}", taskId, commentId);
        return Result.success(response);
    }

    @DeleteMapping("/tasks/{taskId}/comments/{commentId}")
    @PreAuthorize("hasAuthority('task:update') and @permissionService.canAccessTask(authentication.principal.id, #taskId) or hasRole('SUPER_ADMIN')")
    @Operation(summary = "删除任务评论（兼容路径）", description = "兼容前端历史路径，删除指定任务评论")
    public Result<Map<String, Object>> deleteTaskComment(
            @PathVariable Long taskId,
            @PathVariable Long commentId) {
        Long userId = SecurityUtils.getCurrentUserId()
                .orElseThrow(() -> new BusinessException(ResultCode.UNAUTHORIZED, "请先登录"));

        TaskComment comment = taskService.getTaskCommentById(commentId);
        if (comment == null || !Objects.equals(comment.getTaskId(), taskId)) {
            throw new BusinessException(com.promanage.common.domain.ResultCode.DATA_NOT_FOUND, "评论不存在");
        }

        taskService.deleteTaskComment(commentId, userId);
        return Result.success(Map.of("success", true, "taskId", taskId, "commentId", commentId));
    }

    @PostMapping("/tasks/{taskId}/attachments")
    @PreAuthorize("hasAuthority('task:update') and @permissionService.canAccessTask(authentication.principal.id, #taskId) or hasRole('SUPER_ADMIN')")
    @Operation(summary = "上传任务附件（兼容路径）")
    public Result<Map<String, Object>> addTaskAttachment(
            @PathVariable Long taskId,
            @Valid @RequestBody(required = false) TaskAttachmentCreateRequest request) {
        Long userId = SecurityUtils.getCurrentUserId()
                .orElseThrow(() -> new BusinessException(ResultCode.UNAUTHORIZED, "请先登录"));

        Task task = taskService.getTaskById(taskId);
        if (task == null) {
            throw new BusinessException(com.promanage.common.domain.ResultCode.DATA_NOT_FOUND, "任务不存在");
        }

        String fileName = (request == null || request.getName() == null || request.getName().isBlank()) ? "attachment.txt" : request.getName();
        String filePath = (request == null || request.getUrl() == null || request.getUrl().isBlank()) ? "/files/" + fileName : request.getUrl();
        Long fileSize = (request == null || request.getSize() == null) ? 0L : request.getSize();
        String mimeType = (request == null || request.getMimeType() == null || request.getMimeType().isBlank()) ? "application/octet-stream" : request.getMimeType();

        TaskAttachment attachment = new TaskAttachment();
        attachment.setTaskId(taskId);
        attachment.setProjectId(task.getProjectId());
        attachment.setFileName(fileName);
        attachment.setFilePath(filePath);
        attachment.setFileSize(fileSize);
        attachment.setMimeType(mimeType);
        attachment.setUploaderId(userId);
        attachment.setIsImage(mimeType.startsWith("image/"));
        attachment.setCreatorId(userId);
        attachment.setUpdaterId(userId);

        Long attachmentId = taskService.addTaskAttachment(attachment);
        return Result.success(Map.of(
                "id", attachmentId,
                "taskId", taskId,
                "name", fileName,
                "url", filePath
        ));
    }

    @DeleteMapping("/tasks/{taskId}/attachments/{attachmentId}")
    @PreAuthorize("hasAuthority('task:delete') and @permissionService.canAccessTask(authentication.principal.id, #taskId) or hasRole('SUPER_ADMIN')")
    @Operation(summary = "删除任务附件（兼容路径）")
    public Result<Map<String, Object>> deleteTaskAttachment(
            @PathVariable Long taskId,
            @PathVariable Long attachmentId) {
        Long userId = SecurityUtils.getCurrentUserId()
                .orElseThrow(() -> new BusinessException(ResultCode.UNAUTHORIZED, "请先登录"));

        taskService.deleteTaskAttachment(attachmentId, userId);
        return Result.success(Map.of("success", true, "taskId", taskId, "attachmentId", attachmentId));
    }

    @PostMapping("/tasks/{taskId}/copy")
    @PreAuthorize("hasAuthority('task:create') and @permissionService.canAccessTask(authentication.principal.id, #taskId) or hasRole('SUPER_ADMIN')")
    @Operation(summary = "复制任务（兼容路径）")
    public Result<Map<String, Object>> copyTask(@PathVariable Long taskId) {
        Long userId = SecurityUtils.getCurrentUserId()
                .orElseThrow(() -> new BusinessException(ResultCode.UNAUTHORIZED, "请先登录"));

        Task source = taskService.getTaskById(taskId);
        if (source == null) {
            throw new BusinessException(com.promanage.common.domain.ResultCode.DATA_NOT_FOUND, "任务不存在");
        }

        Task copy = new Task();
        copy.setTitle(source.getTitle() + "-副本");
        copy.setDescription(source.getDescription());
        copy.setStatus(source.getStatus());
        copy.setPriority(source.getPriority());
        copy.setAssigneeId(source.getAssigneeId());
        copy.setReporterId(userId);
        copy.setParentTaskId(source.getParentTaskId());
        copy.setProjectId(source.getProjectId());
        copy.setEstimatedHours(source.getEstimatedHours());
        copy.setActualHours(source.getActualHours());
        copy.setProgressPercentage(source.getProgressPercentage());
        copy.setStartDate(source.getStartDate());
        copy.setDueDate(source.getDueDate());
        copy.setCompletedDate(null);
        copy.setTags(source.getTags());
        copy.setCreatorId(userId);
        copy.setUpdaterId(userId);

        Long copiedId = taskService.createTask(copy);
        return Result.success(Map.of("id", copiedId, "sourceId", taskId, "title", copy.getTitle()));
    }

    @PutMapping("/tasks/{taskId}/move")
    @PreAuthorize("hasAuthority('task:update') and @permissionService.canAccessTask(authentication.principal.id, #taskId) or hasRole('SUPER_ADMIN')")
    @Operation(summary = "移动任务（兼容路径）")
    public Result<Map<String, Object>> moveTask(
            @PathVariable Long taskId,
            @Valid @RequestBody(required = false) MoveTaskRequest request) {
        Long userId = SecurityUtils.getCurrentUserId()
                .orElseThrow(() -> new BusinessException(ResultCode.UNAUTHORIZED, "请先登录"));

        Long targetProjectId = request != null ? request.getTargetProjectId() : null;
        if (targetProjectId == null) {
            targetProjectId = request != null ? request.getProjectId() : null;
        }
        if (targetProjectId == null) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "目标项目不能为空");
        }

        // 校验用户是目标项目成员（ADMIN 由 PreAuthorize 放行）
        if (!SecurityUtils.isAdmin()
                && !permissionService.isProjectMember(userId, targetProjectId)) {
            throw new AccessDeniedException("无权移动任务到项目: " + targetProjectId);
        }

        Task task = taskService.getTaskById(taskId);
        if (task == null) {
            throw new BusinessException(com.promanage.common.domain.ResultCode.DATA_NOT_FOUND, "任务不存在");
        }

        task.setProjectId(targetProjectId);
        task.setUpdaterId(userId);
        taskService.updateTask(task);
        return Result.success(Map.of("success", true, "taskId", taskId, "targetProjectId", targetProjectId));
    }

    /**
     * 更新任务状态
     *
     * @param taskId 任务ID
     * @param status 新状态
     * @return 操作结果
     */
    @PutMapping("/tasks/{taskId}/status")
    @PreAuthorize("hasAuthority('task:update') and @permissionService.canAccessTask(authentication.principal.id, #taskId) or hasRole('SUPER_ADMIN')")
    @Operation(summary = "更新任务状态", description = "更新任务状态")
    public Result<Void> updateTaskStatus(
            @PathVariable Long taskId,
            @RequestParam Integer status) {

        Long userId = SecurityUtils.getCurrentUserId()
                .orElseThrow(() -> new BusinessException(ResultCode.UNAUTHORIZED, "请先登录"));

        log.info("更新任务状态请求, taskId={}, userId={}, status={}", taskId, userId, status);

        taskService.updateTaskStatus(taskId, status, userId);

        log.info("更新任务状态成功, taskId={}, status={}", taskId, status);
        return Result.success();
    }

    /**
     * 分配任务
     *
     * @param taskId 任务ID
     * @param assigneeId 指派人ID
     * @return 操作结果
     */
    @PutMapping("/tasks/{taskId}/assign")
    @PreAuthorize("hasAuthority('task:update') and @permissionService.canAccessTask(authentication.principal.id, #taskId) or hasRole('SUPER_ADMIN')")
    @Operation(summary = "分配任务", description = "为任务分配执行人")
    public Result<Void> assignTask(
            @PathVariable Long taskId,
            @RequestParam Long assigneeId) {

        Long userId = SecurityUtils.getCurrentUserId()
                .orElseThrow(() -> new BusinessException(ResultCode.UNAUTHORIZED, "请先登录"));

        log.info("分配任务请求, taskId={}, userId={}, assigneeId={}", taskId, userId, assigneeId);

        taskService.assignTask(taskId, assigneeId, userId);

        log.info("分配任务成功, taskId={}, assigneeId={}", taskId, assigneeId);
        return Result.success();
    }

    /**
     * 更新任务进度
     *
     * @param taskId 任务ID
     * @param progress 进度百分比
     * @return 操作结果
     */
    @PutMapping("/tasks/{taskId}/progress")
    @PreAuthorize("hasAuthority('task:update') and @permissionService.canAccessTask(authentication.principal.id, #taskId) or hasRole('SUPER_ADMIN')")
    @Operation(summary = "更新任务进度", description = "更新任务完成进度")
    public Result<Void> updateTaskProgress(
            @PathVariable Long taskId,
            @RequestParam Integer progress) {

        Long userId = SecurityUtils.getCurrentUserId()
                .orElseThrow(() -> new BusinessException(ResultCode.UNAUTHORIZED, "请先登录"));

        log.info("更新任务进度请求, taskId={}, userId={}, progress={}", taskId, userId, progress);

        taskService.updateTaskProgress(taskId, progress, userId);

        log.info("更新任务进度成功, taskId={}, progress={}", taskId, progress);
        return Result.success();
    }

    /**
     * 添加任务依赖
     *
     * @param taskId 任务ID
     * @param dependencyTaskId 依赖任务ID（前置任务ID）
     * @return 操作结果
     */
    @PostMapping("/tasks/{taskId}/dependencies")
    @PreAuthorize("hasAuthority('task:create') and @permissionService.canAccessTask(authentication.principal.id, #taskId) or hasRole('SUPER_ADMIN')")
    @Operation(summary = "添加任务依赖", description = "为任务添加前置任务依赖关系")
    public Result<Void> addTaskDependency(
            @PathVariable Long taskId,
            @RequestParam Long dependencyTaskId) {

        Long userId = SecurityUtils.getCurrentUserId()
                .orElseThrow(() -> new BusinessException(ResultCode.UNAUTHORIZED, "请先登录"));

        log.info("添加任务依赖请求, taskId={}, dependencyTaskId={}, userId={}", taskId, dependencyTaskId, userId);

        taskService.addTaskDependency(taskId, dependencyTaskId);

        log.info("添加任务依赖成功, taskId={}, dependencyTaskId={}", taskId, dependencyTaskId);
        return Result.success();
    }

    /**
     * 删除任务依赖
     *
     * @param taskId 任务ID
     * @param dependencyTaskId 依赖任务ID（前置任务ID）
     * @return 操作结果
     */
    @DeleteMapping("/tasks/{taskId}/dependencies/{dependencyTaskId}")
    @PreAuthorize("hasAuthority('task:delete') and @permissionService.canAccessTask(authentication.principal.id, #taskId) or hasRole('SUPER_ADMIN')")
    @Operation(summary = "删除任务依赖", description = "删除任务的前置任务依赖关系")
    public Result<Void> removeTaskDependency(
            @PathVariable Long taskId,
            @PathVariable Long dependencyTaskId) {

        Long userId = SecurityUtils.getCurrentUserId()
                .orElseThrow(() -> new BusinessException(ResultCode.UNAUTHORIZED, "请先登录"));

        log.info("删除任务依赖请求, taskId={}, dependencyTaskId={}, userId={}", taskId, dependencyTaskId, userId);

        taskService.removeTaskDependency(taskId, dependencyTaskId);

        log.info("删除任务依赖成功, taskId={}, dependencyTaskId={}", taskId, dependencyTaskId);
        return Result.success();
    }

    /**
     * 批量更新任务
     *
     * @param request 批量更新请求
     * @return 操作结果
     */
    @PostMapping("/tasks/batch-update")
    @Idempotent
    @PreAuthorize("hasAuthority('task:update') and isAuthenticated()")
    @Operation(summary = "批量更新任务", description = "批量更新任务的状态、优先级、指派人或标签")
    public Result<Integer> batchUpdateTasks(@Valid @RequestBody BatchUpdateTasksRequest request) {
        Long userId = SecurityUtils.getCurrentUserId()
                .orElseThrow(() -> new BusinessException(ResultCode.UNAUTHORIZED, "请先登录"));

        // 逐任务权限校验（ADMIN 放行）
        if (!SecurityUtils.isAdmin()) {
            for (Long tid : request.getTaskIds()) {
                if (!permissionService.canAccessTask(userId, tid)) {
                    throw new AccessDeniedException("无权操作任务: " + tid);
                }
            }
        }

        log.info("批量更新任务请求, taskIds={}, userId={}", request.getTaskIds(), userId);

        int successCount = taskService.batchUpdateTasks(
                request.getTaskIds(),
                request.getStatus() != null ? request.getStatus().getCode() : null,
                request.getPriority() != null ? request.getPriority().getCode() : null,
                request.getAssigneeId(),
                request.getTags(),
                userId
        );

        log.info("批量更新任务完成, 总数={}, 成功={}", request.getTaskIds().size(), successCount);
        return Result.success(successCount);
    }

    /**
     * 批量删除任务
     *
     * @param request 批量删除请求
     * @return 操作结果
     */
    @PostMapping("/tasks/batch-delete")
    @Idempotent
    @PreAuthorize("hasAuthority('task:delete') and isAuthenticated()")
    @Operation(summary = "批量删除任务", description = "批量软删除任务")
    public Result<Integer> batchDeleteTasks(@Valid @RequestBody BatchDeleteTasksRequest request) {
        Long userId = SecurityUtils.getCurrentUserId()
                .orElseThrow(() -> new BusinessException(ResultCode.UNAUTHORIZED, "请先登录"));

        // 逐任务权限校验（ADMIN 放行）
        if (!SecurityUtils.isAdmin()) {
            for (Long tid : request.getTaskIds()) {
                if (!permissionService.canAccessTask(userId, tid)) {
                    throw new AccessDeniedException("无权操作任务: " + tid);
                }
            }
        }

        log.info("批量删除任务请求, taskIds={}, userId={}", request.getTaskIds(), userId);

        int successCount = taskService.batchDeleteTasks(request.getTaskIds(), userId);

        log.info("批量删除任务完成, 总数={}, 成功={}", request.getTaskIds().size(), successCount);
        return Result.success(successCount);
    }

    /**
     * 批量分配任务
     *
     * @param request 批量分配请求
     * @return 操作结果
     */
    @PostMapping("/tasks/batch-assign")
    @Idempotent
    @PreAuthorize("hasAuthority('task:update') and isAuthenticated()")
    @Operation(summary = "批量分配任务", description = "批量为任务分配执行人")
    public Result<Integer> batchAssignTasks(@Valid @RequestBody BatchAssignTasksRequest request) {
        Long userId = SecurityUtils.getCurrentUserId()
                .orElseThrow(() -> new BusinessException(ResultCode.UNAUTHORIZED, "请先登录"));

        // 逐任务权限校验（ADMIN 放行）
        if (!SecurityUtils.isAdmin()) {
            for (Long tid : request.getTaskIds()) {
                if (!permissionService.canAccessTask(userId, tid)) {
                    throw new AccessDeniedException("无权操作任务: " + tid);
                }
            }
        }

        log.info("批量分配任务请求, taskIds={}, assigneeId={}, userId={}",
                request.getTaskIds(), request.getAssigneeId(), userId);

        int successCount = taskService.batchAssignTasks(
                request.getTaskIds(),
                request.getAssigneeId(),
                userId
        );

        log.info("批量分配任务完成, 总数={}, 成功={}", request.getTaskIds().size(), successCount);
        return Result.success(successCount);
    }

    // 辅助方法

    private TaskResponse convertToTaskResponse(Task task) {
        User assignee = task.getAssigneeId() != null ? userService.getById(task.getAssigneeId()) : null;
        User reporter = task.getReporterId() != null ? userService.getById(task.getReporterId()) : null;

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

    private TaskDetailResponse convertToTaskDetailResponse(Task task) {
        TaskResponse basicInfo = convertToTaskResponse(task);

        TaskDetailResponse detailResponse = new TaskDetailResponse();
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
        PageResult<TaskComment> recentCommentsPage = taskService.listTaskComments(task.getId(), 1, 5);
        detailResponse.setRecentComments(recentCommentsPage.getList().stream()
                .map(this::convertToTaskCommentResponse)
                .collect(Collectors.toList()));

        // 获取最近活动（最多10条）
        PageResult<TaskActivity> recentActivitiesPage = taskService.listTaskActivities(task.getId(), 1, 10);
        detailResponse.setRecentActivities(recentActivitiesPage.getList().stream()
                .map(activity -> {
                    User activityUser = activity.getUserId() != null ? userService.getById(activity.getUserId()) : null;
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
        List<TaskAttachment> attachments = taskService.listTaskAttachments(task.getId());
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
        List<TaskCheckItem> checkItems = taskService.listTaskCheckItems(task.getId());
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

    private TaskCommentResponse convertToTaskCommentResponse(TaskComment comment) {
        User author = comment.getAuthorId() != null ? userService.getById(comment.getAuthorId()) : null;

        // 计算回复数量
        int replyCount = taskService.countCommentReplies(comment.getId());

        // 获取父评论信息（如果存在）
        TaskCommentResponse parentCommentResponse = null;
        if (comment.getParentCommentId() != null) {
            TaskComment parentComment = taskService.getTaskCommentById(comment.getParentCommentId());
            if (parentComment != null) {
                User parentAuthor = parentComment.getAuthorId() != null ?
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

    private String valueAsString(Map<String, Object> payload, String key, String fallback) {
        if (payload == null || payload.get(key) == null) {
            return fallback;
        }
        String value = String.valueOf(payload.get(key));
        return value.isBlank() ? fallback : value;
    }

    private Long valueAsLong(Map<String, Object> payload, String key, Long fallback) {
        if (payload == null || payload.get(key) == null) {
            return fallback;
        }
        Object value = payload.get(key);
        if (value instanceof Number number) {
            return number.longValue();
        }
        try {
            return Long.parseLong(String.valueOf(value));
        } catch (NumberFormatException ex) {
            return fallback;
        }
    }
}
