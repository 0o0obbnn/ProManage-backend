package com.promanage.api.controller;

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
import java.util.Map;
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
    public Result<List<SubTaskResponse>> getSubTasks(@PathVariable Long taskId) {
        log.info("获取子任务列表, taskId={}", taskId);
        List<Task> subtasks = taskService.listSubtasks(taskId);
        List<SubTaskResponse> responses = subtasks.stream()
                .map(this::convertToSubTaskResponse)
                .collect(Collectors.toList());
        return Result.success(responses);
    }

    @PostMapping("/tasks/{taskId}/subtasks")
    @PreAuthorize("@permissionService.canAccessTask(authentication.principal.id, #taskId) or hasRole('SUPER_ADMIN')")
    @Operation(summary = "创建子任务")
    public Result<SubTaskResponse> createSubTask(
            @PathVariable Long taskId,
            @RequestBody Map<String, Object> body) {
        String title = (String) body.get("title");
        Long assigneeId = body.get("assigneeId") != null ? Long.valueOf(body.get("assigneeId").toString()) : null;
        log.info("创建子任务, taskId={}, title={}, assigneeId={}", taskId, title, assigneeId);

        Long currentUserId = SecurityUtils.getCurrentUserId()
                .orElseThrow(() -> new BusinessException(ResultCode.UNAUTHORIZED));

        Task parentTask = taskService.getTaskById(taskId);
        if (parentTask == null) {
            throw new BusinessException("父任务不存在");
        }

        Task subtask = new Task();
        subtask.setProjectId(parentTask.getProjectId());
        subtask.setParentTaskId(taskId);
        subtask.setTitle(title);
        subtask.setStatus(0); // 0-TODO
        subtask.setPriority(2); // 2-MEDIUM
        subtask.setReporterId(currentUserId);
        subtask.setAssigneeId(assigneeId);
        subtask.setCreatorId(currentUserId);
        subtask.setUpdaterId(currentUserId);

        Long subtaskId = taskService.createTask(subtask);
        Task created = taskService.getTaskById(subtaskId);
        return Result.success(convertToSubTaskResponse(created));
    }

    @PutMapping("/subtasks/{id}")
    @PreAuthorize("@permissionService.canAccessTask(authentication.principal.id, #id) or hasRole('SUPER_ADMIN')")
    @Operation(summary = "更新子任务")
    public Result<SubTaskResponse> updateSubTask(
            @PathVariable Long id,
            @RequestBody Map<String, Object> body) {
        log.info("更新子任务, id={}", id);
        Task subtask = taskService.getTaskById(id);
        if (subtask == null) {
            throw new BusinessException("子任务不存在");
        }

        Long currentUserId = SecurityUtils.getCurrentUserId()
                .orElseThrow(() -> new BusinessException(ResultCode.UNAUTHORIZED));

        if (body.containsKey("title")) {
            subtask.setTitle((String) body.get("title"));
        }
        if (body.containsKey("assigneeId")) {
            Object assId = body.get("assigneeId");
            subtask.setAssigneeId(assId != null ? Long.valueOf(assId.toString()) : null);
        }
        if (body.containsKey("completed")) {
            Boolean completed = (Boolean) body.get("completed");
            subtask.setStatus(Boolean.TRUE.equals(completed) ? 3 : 0);
        }

        subtask.setUpdaterId(currentUserId);
        taskService.updateTask(subtask);

        Task updated = taskService.getTaskById(id);
        return Result.success(convertToSubTaskResponse(updated));
    }

    @DeleteMapping("/subtasks/{id}")
    @PreAuthorize("@permissionService.canAccessTask(authentication.principal.id, #id) or hasRole('SUPER_ADMIN')")
    @Operation(summary = "删除子任务")
    public Result<Void> deleteSubTask(@PathVariable Long id) {
        log.info("删除子任务, id={}", id);
        Long currentUserId = SecurityUtils.getCurrentUserId()
                .orElseThrow(() -> new BusinessException(ResultCode.UNAUTHORIZED));
        taskService.deleteTask(id, currentUserId);
        return Result.success();
    }

    @PutMapping("/subtasks/{id}/toggle")
    @PreAuthorize("@permissionService.canAccessTask(authentication.principal.id, #id) or hasRole('SUPER_ADMIN')")
    @Operation(summary = "切换子任务完成状态")
    public Result<SubTaskResponse> toggleSubTaskComplete(
            @PathVariable Long id,
            @RequestBody Map<String, Boolean> body) {
        Boolean completed = body.get("completed");
        log.info("切换子任务完成状态, id={}, completed={}", id, completed);

        Task subtask = taskService.getTaskById(id);
        if (subtask == null) {
            throw new BusinessException("子任务不存在");
        }

        Long currentUserId = SecurityUtils.getCurrentUserId()
                .orElseThrow(() -> new BusinessException(ResultCode.UNAUTHORIZED));

        subtask.setStatus(Boolean.TRUE.equals(completed) ? 3 : 0);
        subtask.setUpdaterId(currentUserId);
        taskService.updateTask(subtask);

        Task updated = taskService.getTaskById(id);
        return Result.success(convertToSubTaskResponse(updated));
    }

    private SubTaskResponse convertToSubTaskResponse(Task task) {
        SubTaskUser assignee = null;
        if (task.getAssigneeId() != null) {
            User user = userService.getById(task.getAssigneeId());
            if (user != null) {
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
