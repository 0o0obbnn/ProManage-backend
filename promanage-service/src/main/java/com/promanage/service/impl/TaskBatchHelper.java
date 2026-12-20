package com.promanage.service.impl;

import com.promanage.common.domain.ResultCode;
import com.promanage.common.entity.User;
import com.promanage.common.exception.BusinessException;
import com.promanage.service.entity.Task;
import com.promanage.service.mapper.TaskMapper;
import com.promanage.service.mapper.UserMapper;
import com.promanage.service.ITaskService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;

@Slf4j
@Component
@RequiredArgsConstructor
public class TaskBatchHelper {

    private final TaskMapper taskMapper;
    private final UserMapper userMapper;

    @Transactional(rollbackFor = Exception.class)
    public int batchUpdateTasks(final List<Long> taskIds, final Integer status, final Integer priority,
                               final Long assigneeId, final String tags, final Long userId,
                               final ITaskService taskService) {
        log.info("批量更新任务, taskIds={}, status={}, priority={}, assigneeId={}, tags={}, userId={}",
                taskIds, status, priority, assigneeId, tags, userId);

        if (taskIds == null || taskIds.isEmpty()) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "任务ID列表不能为空");
        }

        if (assigneeId != null) {
            validateUserExists(assigneeId);
        }

        int successCount = 0;
        for (final Long taskId : taskIds) {
            try {
                final Task task = taskMapper.selectById(taskId);
                if (task == null || task.getDeleted()) {
                    continue;
                }

                if (!taskService.hasTaskPermission(taskId, userId)) {
                    continue;
                }

                final Task updateTask = new Task();
                updateTask.setId(taskId);
                updateTask.setUpdaterId((long) userId);

                boolean needUpdate = false;

                if (status != null) {
                    validateStatusTransition(task.getStatus(), status);
                    updateTask.setStatus(status);
                    needUpdate = true;
                    if (status == 3) {
                        updateTask.setCompletedDate(LocalDate.now());
                    }
                }

                if (priority != null) {
                    updateTask.setPriority(priority);
                    needUpdate = true;
                }

                if (assigneeId != null) {
                    updateTask.setAssigneeId(assigneeId);
                    needUpdate = true;
                }

                if (tags != null) {
                    updateTask.setTags(tags);
                    needUpdate = true;
                }

                if (needUpdate) {
                    taskMapper.updateById(updateTask);
                    successCount++;
                }
            } catch (Exception e) {
                log.error("批量更新任务失败, taskId={}", taskId, e);
            }
        }
        return successCount;
    }

    @Transactional(rollbackFor = Exception.class)
    public int batchDeleteTasks(final List<Long> taskIds, final Long userId, final ITaskService taskService) {
        log.info("批量删除任务, taskIds={}, userId={}", taskIds, userId);

        if (taskIds == null || taskIds.isEmpty()) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "任务ID列表不能为空");
        }

        int successCount = 0;
        for (final Long taskId : taskIds) {
            try {
                final Task task = taskMapper.selectById(taskId);
                if (task == null || task.getDeleted()) {
                    continue;
                }

                if (!taskService.hasTaskPermission(taskId, userId)) {
                    continue;
                }

                final List<Task> subtasks = taskService.listSubtasks(taskId);
                if (!subtasks.isEmpty()) {
                    continue;
                }

                final Task deleteTask = new Task();
                deleteTask.setId(taskId);
                deleteTask.setDeleted(true);
                deleteTask.setUpdaterId((long) userId);
                taskMapper.updateById(deleteTask);

                successCount++;
            } catch (Exception e) {
                log.error("批量删除任务失败, taskId={}", taskId, e);
            }
        }
        return successCount;
    }

    @Transactional(rollbackFor = Exception.class)
    public int batchAssignTasks(final List<Long> taskIds, final Long assigneeId, final Long userId,
                                final ITaskService taskService) {
        log.info("批量分配任务, taskIds={}, assigneeId={}, userId={}", taskIds, assigneeId, userId);

        if (taskIds == null || taskIds.isEmpty()) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "任务ID列表不能为空");
        }

        if (assigneeId == null) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "指派人ID不能为空");
        }

        validateUserExists(assigneeId);

        int successCount = 0;
        for (final Long taskId : taskIds) {
            try {
                taskService.getTaskById(taskId);
                if (!taskService.hasTaskPermission(taskId, userId)) {
                    continue;
                }

                final Task task = new Task();
                task.setId(taskId);
                task.setAssigneeId(assigneeId);
                task.setUpdaterId((long) userId);
                taskMapper.updateById(task);

                successCount++;
            } catch (Exception e) {
                log.error("批量分配任务失败, taskId={}", taskId, e);
            }
        }
        return successCount;
    }

    private void validateUserExists(final Long userId) {
        final User user = userMapper.selectById(userId);
        if (user == null || user.getDeleted()) {
            throw new BusinessException(com.promanage.common.domain.ResultCode.DATA_NOT_FOUND, "用户不存在");
        }
    }

    private void validateStatusTransition(final Integer oldStatus, final Integer newStatus) {
        if (oldStatus.equals(newStatus)) {
            return;
        }
        if (oldStatus == 3 || oldStatus == 4) {
            throw new BusinessException(ResultCode.INVALID_STATUS, "已完成或已取消的任务不能再改变状态");
        }
    }
}
