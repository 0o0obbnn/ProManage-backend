package com.promanage.api.controller;

import com.promanage.api.dto.request.CreateSubTaskRequest;
import com.promanage.api.dto.request.ToggleSubTaskRequest;
import com.promanage.api.dto.request.UpdateSubTaskRequest;
import jakarta.validation.Valid;
import com.promanage.common.domain.Result;
import com.promanage.common.domain.ResultCode;
import com.promanage.common.entity.User;
import com.promanage.common.exception.BusinessException;
import com.promanage.infrastructure.security.SecurityUtils;
import com.promanage.service.entity.Task;
import com.promanage.service.ITaskService;
import com.promanage.service.IUserService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.Builder;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;

@Slf4j
@RestController
@RequestMapping("/api/v1")
@Tag(name = "子任务管理", description = "提供子任务的创建、查询、更新、删除等接口")
@RequiredArgsConstructor
public class SubTaskController {

    private final ITaskService taskService;
    private final IUserService userService;

    @Data
    @Builder
    public static class SubTaskResponse {
        private Long id;
        private Long taskId;
        private String title;
        private Boolean completed;
        private SubTaskUser assignee;
        private LocalDateTime createdAt;
        private LocalDateTime updatedAt;
    }

    @Data
    @Builder
    public static class SubTaskUser {
        private Long id;
        private String name;
        private String avatar;
        private String email;
    }

    @GetMapping("/tasks/{taskId}/subtasks")
    @PreAuthorize("@permissionService.canAccessTask(authentication.principal.id, #taskId) or hasRole('SUPER_ADMIN')")
    @Operation(summary = "获取子任务列表")
    public Result<List<SubTaskResponse>> getSubTasks(@PathVariable final Long taskId) {
        log.info("获取子任务列表, taskId={}", taskId);
        final List<Task> subtasks = taskService.listSubtasks(taskId);
        final List<SubTaskResponse> responses = subtasks.stream()
                .map(this::convertToSubTaskResponse)
                .collect(Collectors.toList());
        return Result.success(responses);
    }

    @PostMapping("/tasks/{taskId}/subtasks")
    @PreAuthorize("@permissionService.canAccessTask(authentication.principal.id, #taskId) or hasRole('SUPER_ADMIN')")
    @Operation(summary = "创建子任务")
    public Result<SubTaskResponse> createSubTask(
            @PathVariable final Long taskId,
            @Valid @RequestBody final CreateSubTaskRequest request) {
        final String title = request.getTitle();
        final Long assigneeId = request.getAssigneeId();
        log.info("创建子任务, taskId={}, title={}, assigneeId={}", taskId, title, assigneeId);

        final Long currentUserId = SecurityUtils.getCurrentUserId()
                .orElseThrow(() -> new BusinessException(ResultCode.UNAUTHORIZED));

        final Task parentTask = taskService.getTaskById(taskId);
        if (parentTask == null) {
            throw new BusinessException(com.promanage.common.domain.ResultCode.DATA_NOT_FOUND, "父任务不存在");
        }

        final Task subtask = new Task();
        subtask.setProjectId(parentTask.getProjectId());
        subtask.setParentTaskId(taskId);
        subtask.setTitle(title);
        subtask.setStatus(0); // 0-TODO
        subtask.setPriority(2); // 2-MEDIUM
        subtask.setReporterId(currentUserId);
        subtask.setAssigneeId(assigneeId);
        subtask.setCreatorId(currentUserId);
        subtask.setUpdaterId(currentUserId);

        final Long subtaskId = taskService.createTask(subtask);
        final Task created = taskService.getTaskById(subtaskId);
        return Result.success(convertToSubTaskResponse(created));
    }

    @PutMapping("/subtasks/{id}")
    @PreAuthorize("@permissionService.canAccessTask(authentication.principal.id, #id) or hasRole('SUPER_ADMIN')")
    @Operation(summary = "更新子任务")
    public Result<SubTaskResponse> updateSubTask(
            @PathVariable final Long id,
            @RequestBody final UpdateSubTaskRequest request) {
        log.info("更新子任务, id={}", id);
        final Task subtask = taskService.getTaskById(id);
        if (subtask == null) {
            throw new BusinessException(com.promanage.common.domain.ResultCode.DATA_NOT_FOUND, "子任务不存在");
        }

        final Long currentUserId = SecurityUtils.getCurrentUserId()
                .orElseThrow(() -> new BusinessException(ResultCode.UNAUTHORIZED));

        if (request.getTitle() != null) {
            subtask.setTitle(request.getTitle());
        }
        if (request.getAssigneeId() != null) {
            subtask.setAssigneeId(request.getAssigneeId());
        }
        if (request.getCompleted() != null) {
            subtask.setStatus(Boolean.TRUE.equals(request.getCompleted()) ? 3 : 0);
        }

        subtask.setUpdaterId(currentUserId);
        taskService.updateTask(subtask);

        final Task updated = taskService.getTaskById(id);
        return Result.success(convertToSubTaskResponse(updated));
    }

    @DeleteMapping("/subtasks/{id}")
    @PreAuthorize("@permissionService.canAccessTask(authentication.principal.id, #id) or hasRole('SUPER_ADMIN')")
    @Operation(summary = "删除子任务")
    public Result<Void> deleteSubTask(@PathVariable final Long id) {
        log.info("删除子任务, id={}", id);
        final Long currentUserId = SecurityUtils.getCurrentUserId()
                .orElseThrow(() -> new BusinessException(ResultCode.UNAUTHORIZED));
        taskService.deleteTask(id, currentUserId);
        return Result.success();
    }

    @PutMapping("/subtasks/{id}/toggle")
    @PreAuthorize("@permissionService.canAccessTask(authentication.principal.id, #id) or hasRole('SUPER_ADMIN')")
    @Operation(summary = "切换子任务完成状态")
    public Result<SubTaskResponse> toggleSubTaskComplete(
            @PathVariable final Long id,
            @Valid @RequestBody final ToggleSubTaskRequest request) {
        final Boolean completed = request.getCompleted();
        log.info("切换子任务完成状态, id={}, completed={}", id, completed);

        final Task subtask = taskService.getTaskById(id);
        if (subtask == null) {
            throw new BusinessException(com.promanage.common.domain.ResultCode.DATA_NOT_FOUND, "子任务不存在");
        }

        final Long currentUserId = SecurityUtils.getCurrentUserId()
                .orElseThrow(() -> new BusinessException(ResultCode.UNAUTHORIZED));

        subtask.setStatus(Boolean.TRUE.equals(completed) ? 3 : 0);
        subtask.setUpdaterId(currentUserId);
        taskService.updateTask(subtask);

        final Task updated = taskService.getTaskById(id);
        return Result.success(convertToSubTaskResponse(updated));
    }

    private SubTaskResponse convertToSubTaskResponse(final Task task) {
        SubTaskUser assignee = null;
        if (task.getAssigneeId() != null
                && userService.getById(task.getAssigneeId()) instanceof User user) {
            String name = user.getRealName();
            if (name == null || name.isBlank()) {
                name = user.getUsername();
            }
            assignee = SubTaskUser.builder()
                    .id(user.getId())
                    .name(name)
                    .avatar(user.getAvatar())
                    .email(user.getEmail())
                    .build();
        }

        return SubTaskResponse.builder()
                .id(task.getId())
                .taskId(task.getParentTaskId())
                .title(task.getTitle())
                .completed(task.getStatus() != null && task.getStatus() == 3)
                .assignee(assignee)
                .createdAt(task.getCreateTime())
                .updatedAt(task.getUpdateTime())
                .build();
    }
}
