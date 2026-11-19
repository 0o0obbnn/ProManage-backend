package com.promanage.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.promanage.common.result.PageResult;
import com.promanage.common.domain.ResultCode;
import com.promanage.common.exception.BusinessException;
import com.promanage.service.entity.Project;
import com.promanage.service.entity.ProjectMember;
import com.promanage.service.entity.Task;
import com.promanage.service.entity.TaskActivity;
import com.promanage.service.entity.TaskAttachment;
import com.promanage.service.entity.TaskCheckItem;
import com.promanage.service.entity.TaskComment;
import com.promanage.service.entity.TaskDependency;
import com.promanage.common.entity.User;
import com.promanage.common.enums.TaskStatus;
import com.promanage.service.entity.Document;
import com.promanage.service.mapper.ProjectMapper;
import com.promanage.service.mapper.ProjectMemberMapper;
import com.promanage.service.mapper.TaskMapper;
import com.promanage.service.mapper.TaskCommentMapper;
import com.promanage.service.mapper.TaskDependencyMapper;
import com.promanage.service.mapper.UserMapper;
import com.promanage.service.mapper.TaskActivityMapper;
import com.promanage.service.mapper.TaskAttachmentMapper;
import com.promanage.service.mapper.TaskCheckItemMapper;
import com.promanage.service.mapper.DocumentMapper;

import com.promanage.service.search.SearchIndexingService;
import com.promanage.service.ITaskService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class TaskServiceImpl implements ITaskService {

    private final TaskMapper taskMapper;
    private final TaskCommentMapper taskCommentMapper;
    private final TaskDependencyMapper taskDependencyMapper;
    private final ProjectMapper projectMapper;
    private final UserMapper userMapper;
    private final TaskActivityMapper taskActivityMapper;
    private final TaskAttachmentMapper taskAttachmentMapper;
    private final TaskCheckItemMapper taskCheckItemMapper;
    private final DocumentMapper documentMapper;
    private final ProjectMemberMapper projectMemberMapper;
    private final SearchIndexingService searchIndexingService;
    private final TaskBatchHelper taskBatchHelper;


    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long createTask(final Task task) {
        log.info("创建任务, projectId={}, title={}", task.getProjectId(), task.getTitle());

        validateProjectAccess(task.getProjectId());

        if (task.getAssigneeId() != null) {
            validateUserExists(task.getAssigneeId());
        }

        if (task.getParentTaskId() != null) {
            validateTaskExists(task.getParentTaskId());
        }

        if (task.getStatus() == null) {
            task.setStatus(0);
        }
        if (task.getPriority() == null) {
            task.setPriority(2);
        }
        if (task.getProgressPercentage() == null) {
            task.setProgressPercentage(0);
        }

        taskMapper.insert(task);
        triggerIndexTask(task);

        log.info("任务创建成功, taskId={}", task.getId());
        return task.getId();
    }

    @Override
    @Cacheable(value = "tasks", key = "#taskId")
    public Task getTaskById(final Long taskId) {
        return taskMapper.selectById(taskId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    @CacheEvict(value = "tasks", key = "#task.id")
    public void updateTask(final Task task) {
        log.info("更新任务, taskId={}", task.getId());

        final Task existingTask = taskMapper.selectById(task.getId());
        if (existingTask == null) {
            throw new BusinessException(com.promanage.common.domain.ResultCode.DATA_NOT_FOUND, "任务不存在");
        }

        validateTaskAccess(task.getId(), task.getUpdaterId());

        if (task.getStatus() != null) {
            validateStatusTransition(existingTask.getStatus(), task.getStatus());
        }

        taskMapper.updateById(task);
        recordTaskActivity(task.getId(), task.getUpdaterId(), "UPDATE", "更新了任务信息");
        triggerIndexTask(task);

        log.info("任务更新成功, taskId={}", task.getId());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    @CacheEvict(value = "tasks", key = "#taskId")
    public void deleteTask(final Long taskId, final Long userId) {
        log.info("删除任务, taskId={}, userId={}", taskId, userId);

        validateTaskExists(taskId);
        validateTaskAccess(taskId, userId);

        // 检查是否有子任务
        final List<Task> subtasks = listSubtasks(taskId);
        if (!subtasks.isEmpty()) {
            throw new BusinessException(ResultCode.OPERATION_FAILED, "存在子任务，无法删除");
        }

        // 软删除
        final Task task = new Task();
        task.setId(taskId);
        task.setDeleted(true);
        task.setUpdaterId((long) userId);
        taskMapper.updateById(task);

        // 记录活动
        recordTaskActivity(taskId, userId, "DELETE", "删除了任务");

        triggerDeleteTask(taskId);

        log.info("任务删除成功, taskId={}", taskId);
    }

    @Override
    public PageResult<Task> listTasks(final Long projectId, final Integer page, final Integer size,
                                     final Integer status, final Integer priority, final Long assigneeId, final Long reporterId) {
        log.debug("获取项目任务列表, projectId={}, page={}, size={}, status={}, priority={}, assigneeId={}, reporterId={}",
                projectId, page, size, status, priority, assigneeId, reporterId);

        final LambdaQueryWrapper<Task> wrapper = new LambdaQueryWrapper<Task>()
                .eq(Task::getProjectId, projectId)
                .eq(Task::getDeleted, false)
                .orderByDesc(Task::getCreateTime);

        // 添加筛选条件
        if (status != null) {
            wrapper.eq(Task::getStatus, status);
        }
        if (priority != null) {
            wrapper.eq(Task::getPriority, priority);
        }
        if (assigneeId != null) {
            wrapper.eq(Task::getAssigneeId, assigneeId);
        }
        if (reporterId != null) {
            wrapper.eq(Task::getReporterId, reporterId);
        }

        final IPage<Task> taskPage = taskMapper.selectPage(new Page<>(page, size), wrapper);

        return PageResult.of(taskPage.getRecords(), taskPage.getTotal(), page, size);
    }

    @Override
    public List<Long> findTaskIdsByProject(final Long projectId) {
        // SP-3 R5: 仅查 id 列,避免加载全部任务字段(listTasks(10000) OOM)
        return taskMapper.selectList(new LambdaQueryWrapper<Task>()
                .select(Task::getId)
                .eq(Task::getProjectId, projectId)
                .eq(Task::getDeleted, false))
                .stream()
                .map(Task::getId)
                .toList();
    }

    @Override
    public PageResult<Task> listTasksByAssignee(final Long userId, final Integer page, final Integer size, final Integer status) {
        log.debug("获取用户负责的任务列表, userId={}, page={}, size={}, status={}", userId, page, size, status);

        final LambdaQueryWrapper<Task> wrapper = new LambdaQueryWrapper<Task>()
                .eq(Task::getAssigneeId, userId)
                .eq(Task::getDeleted, false)
                .orderByDesc(Task::getCreateTime);

        if (status != null) {
            wrapper.eq(Task::getStatus, status);
        }

        final IPage<Task> taskPage = taskMapper.selectPage(new Page<>(page, size), wrapper);

        return PageResult.of(taskPage.getRecords(), taskPage.getTotal(), page, size);
    }

    @Override
    public PageResult<Task> listTasksByReporter(final Long userId, final Integer page, final Integer size, final Integer status) {
        log.debug("获取用户创建的任务列表, userId={}, page={}, size={}, status={}", userId, page, size, status);

        final LambdaQueryWrapper<Task> wrapper = new LambdaQueryWrapper<Task>()
                .eq(Task::getReporterId, userId)
                .eq(Task::getDeleted, false)
                .orderByDesc(Task::getCreateTime);

        if (status != null) {
            wrapper.eq(Task::getStatus, status);
        }

        final IPage<Task> taskPage = taskMapper.selectPage(new Page<>(page, size), wrapper);

        return PageResult.of(taskPage.getRecords(), taskPage.getTotal(), page, size);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    @CacheEvict(value = "tasks", key = "#taskId")
    public void updateTaskStatus(final Long taskId, final Integer status, final Long userId) {
        log.info("更新任务状态, taskId={}, status={}, userId={}", taskId, status, userId);

        validateTaskExists(taskId);
        validateTaskAccess(taskId, userId);

        final Task existingTask = taskMapper.selectById(taskId);
        validateStatusTransition(existingTask.getStatus(), status);

        // B4: 关闭主任务（DONE）前检查子任务是否全部完成（DDD 聚合根不变量）
        if (TaskStatus.DONE.getCode().equals(status)) {
            final List<Task> subtasks = listSubtasks(taskId);
            final List<Task> openSubtasks = subtasks.stream()
                    .filter(s -> !TaskStatus.DONE.getCode().equals(s.getStatus()))
                    .collect(java.util.stream.Collectors.toList());
            if (!openSubtasks.isEmpty()) {
                throw new BusinessException(ResultCode.OPERATION_FAILED,
                        "存在 " + openSubtasks.size() + " 个未完成的子任务，无法关闭主任务");
            }
        }

        // B5: 转 IN_PROGRESS 前检查前置依赖任务是否全部完成（DDD 聚合根不变量）
        if (TaskStatus.IN_PROGRESS.getCode().equals(status)
                && !TaskStatus.IN_PROGRESS.getCode().equals(existingTask.getStatus())) {
            final List<TaskDependency> deps = taskDependencyMapper.selectList(
                    new LambdaQueryWrapper<TaskDependency>()
                            .eq(TaskDependency::getDependentTaskId, taskId));
            List<Long> blockedBy = deps.stream()
                    .map(TaskDependency::getPrerequisiteTaskId)
                    .distinct()
                    .collect(java.util.stream.Collectors.toList());
            // M1 修复: 批量查询替代逐个 selectById（消除 N+1）
            final List<Task> prerequisites = blockedBy.isEmpty()
                    ? java.util.Collections.emptyList()
                    : taskMapper.selectBatchIds(blockedBy);
            blockedBy = prerequisites.stream()
                    .filter(dep -> !TaskStatus.DONE.getCode().equals(dep.getStatus()))
                    .map(Task::getId)
                    .collect(java.util.stream.Collectors.toList());
            if (!blockedBy.isEmpty()) {
                throw new BusinessException(ResultCode.OPERATION_FAILED,
                        "存在 " + blockedBy.size() + " 个未完成的前置依赖任务，无法开始");
            }
        }

        final Task task = new Task();
        task.setId(taskId);
        task.setStatus(status);
        task.setUpdaterId((long) userId);

        // 如果状态变为已完成，设置完成日期
        if (TaskStatus.DONE.getCode().equals(status)) {
            task.setCompletedDate(java.time.LocalDate.now());
        }

        taskMapper.updateById(task);
        
        // 记录活动
        recordTaskActivity(taskId, userId, "STATUS_CHANGE", "更改状态为: " + getStatusName(status));

        log.info("任务状态更新成功, taskId={}, status={}", taskId, status);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    @CacheEvict(value = "tasks", key = "#taskId")
    public void assignTask(final Long taskId, final Long assigneeId, final Long userId) {
        log.info("分配任务, taskId={}, assigneeId={}, userId={}", taskId, assigneeId, userId);

        validateTaskExists(taskId);
        validateTaskAccess(taskId, userId);
        validateUserExists(assigneeId);

        final Task task = new Task();
        task.setId(taskId);
        task.setAssigneeId(assigneeId);
        task.setUpdaterId((long) userId);

        taskMapper.updateById(task);
        
        // 记录活动
        final User assignee = userMapper.selectById(assigneeId);
        final String assigneeName = assignee != null ? assignee.getUsername() : String.valueOf(assigneeId);
        recordTaskActivity(taskId, userId, "ASSIGN", "指派了任务给: " + assigneeName);

        log.info("任务分配成功, taskId={}, assigneeId={}", taskId, assigneeId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    @CacheEvict(value = "tasks", key = "#taskId")
    public void updateTaskProgress(final Long taskId, final Integer progress, final Long userId) {
        log.info("更新任务进度, taskId={}, progress={}, userId={}", taskId, progress, userId);

        validateTaskExists(taskId);
        validateTaskAccess(taskId, userId);

        if (progress < 0 || progress > 100) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "进度必须在0-100之间");
        }

        final Task task = new Task();
        task.setId(taskId);
        task.setProgressPercentage(progress);
        task.setUpdaterId((long) userId);

        // 如果进度达到100%，自动将状态设置为已完成
        if (progress == 100) {
            task.setStatus(3); // 已完成
            task.setCompletedDate(java.time.LocalDate.now());
        }

        taskMapper.updateById(task);
        
        // 记录活动
        recordTaskActivity(taskId, userId, "PROGRESS", "更新了进度为: " + progress + "%");

        log.info("任务进度更新成功, taskId={}, progress={}", taskId, progress);
    }

    @Override
    public List<Task> listSubtasks(final Long parentTaskId) {
        log.debug("获取子任务列表, parentTaskId={}", parentTaskId);

        final LambdaQueryWrapper<Task> wrapper = new LambdaQueryWrapper<Task>()
                .eq(Task::getParentTaskId, parentTaskId)
                .eq(Task::getDeleted, false)
                .orderByAsc(Task::getCreateTime);

        return taskMapper.selectList(wrapper);
    }

    @Override
    public List<Task> listTaskDependencies(final Long taskId) {
        log.debug("获取任务依赖列表, taskId={}", taskId);

        // 查询该任务依赖的所有前置任务ID
        final List<Long> prerequisiteTaskIds = taskDependencyMapper.findPrerequisiteTaskIds(taskId);

        if (prerequisiteTaskIds.isEmpty()) {
            return new ArrayList<>();
        }

        // 批量查询前置任务详情
        final LambdaQueryWrapper<Task> wrapper = new LambdaQueryWrapper<Task>()
                .in(Task::getId, prerequisiteTaskIds)
                .eq(Task::getDeleted, false);
        final List<Task> prerequisiteTasks = taskMapper.selectList(wrapper);

        log.debug("任务依赖查询完成, taskId={}, 依赖任务数={}", taskId, prerequisiteTasks.size());
        return prerequisiteTasks;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void addTaskDependency(final Long taskId, final Long dependencyTaskId) {
        log.info("添加任务依赖, taskId={}, dependencyTaskId={}", taskId, dependencyTaskId);

        // 验证两个任务都存在
        validateTaskExists(taskId);
        validateTaskExists(dependencyTaskId);

        // 验证不能依赖自己
        if (taskId.equals(dependencyTaskId)) {
            throw new BusinessException(ResultCode.INVALID_STATUS, "任务不能依赖自己");
        }

        // 检查是否已存在依赖关系
        if (taskDependencyMapper.existsDependency(dependencyTaskId, taskId)) {
            log.warn("任务依赖关系已存在, taskId={}, dependencyTaskId={}", taskId, dependencyTaskId);
            throw new BusinessException(com.promanage.common.domain.ResultCode.DATA_ALREADY_EXISTS, "任务依赖关系已存在");
        }

        // 检查是否会形成循环依赖
        if (wouldCreateCircularDependency(taskId, dependencyTaskId)) {
            throw new BusinessException(ResultCode.INVALID_STATUS, "添加此依赖会形成循环依赖");
        }

        // 创建依赖关系
        final TaskDependency dependency = new TaskDependency();
        dependency.setPrerequisiteTaskId(dependencyTaskId); // dependencyTaskId 是前置任务
        dependency.setDependentTaskId(taskId); // taskId 依赖于 dependencyTaskId
        dependency.setDependencyType("FINISH_TO_START"); // 默认类型：完成-开始
        dependency.setCreateTime(java.time.LocalDateTime.now());

        taskDependencyMapper.insert(dependency);

        log.info("任务依赖添加成功, taskId={}, dependencyTaskId={}", taskId, dependencyTaskId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void removeTaskDependency(final Long taskId, final Long dependencyTaskId) {
        log.info("移除任务依赖, taskId={}, dependencyTaskId={}", taskId, dependencyTaskId);

        // 验证两个任务都存在
        validateTaskExists(taskId);
        validateTaskExists(dependencyTaskId);

        // 删除依赖关系
        final int deleted = taskDependencyMapper.deleteDependency(dependencyTaskId, taskId);

        if (deleted == 0) {
            log.warn("任务依赖关系不存在, taskId={}, dependencyTaskId={}", taskId, dependencyTaskId);
            throw new BusinessException(com.promanage.common.domain.ResultCode.DATA_NOT_FOUND, "任务依赖关系不存在");
        }

        log.info("任务依赖移除成功, taskId={}, dependencyTaskId={}", taskId, dependencyTaskId);
    }

    @Override
    public int countTasksByProject(final Long projectId) {
        log.debug("统计项目任务数量, projectId={}", projectId);

        final LambdaQueryWrapper<Task> wrapper = new LambdaQueryWrapper<Task>()
                .eq(Task::getProjectId, projectId)
                .eq(Task::getDeleted, false);

        return Math.toIntExact(taskMapper.selectCount(wrapper));
    }

    @Override
    public int countTasksByAssignee(final Long userId, final Integer status) {
        log.debug("统计用户负责的任务数量, userId={}, status={}", userId, status);

        final LambdaQueryWrapper<Task> wrapper = new LambdaQueryWrapper<Task>()
                .eq(Task::getAssigneeId, userId)
                .eq(Task::getDeleted, false);

        if (status != null) {
            wrapper.eq(Task::getStatus, status);
        }

        return Math.toIntExact(taskMapper.selectCount(wrapper));
    }

    @Override
    public PageResult<TaskComment> listTaskComments(final Long taskId, final Integer page, final Integer size) {
        log.debug("获取任务评论列表, taskId={}, page={}, size={}", taskId, page, size);

        final LambdaQueryWrapper<TaskComment> wrapper = new LambdaQueryWrapper<TaskComment>()
                .eq(TaskComment::getTaskId, taskId)
                .eq(TaskComment::getStatus, 0) // 正常状态
                .orderByDesc(TaskComment::getCreateTime);

        final IPage<TaskComment> commentPage = taskCommentMapper.selectPage(new Page<>(page, size), wrapper);

        return PageResult.of(commentPage.getRecords(), commentPage.getTotal(), page, size);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long addTaskComment(final TaskComment comment) {
        log.info("添加任务评论, taskId={}, authorId={}", comment.getTaskId(), comment.getAuthorId());

        validateTaskExists(comment.getTaskId());
        validateTaskAccess(comment.getTaskId(), comment.getAuthorId());

        // 验证父评论是否存在
        if (comment.getParentCommentId() != null) {
            final TaskComment parentComment = taskCommentMapper.selectById(comment.getParentCommentId());
            if (parentComment == null || !parentComment.getTaskId().equals(comment.getTaskId())) {
                throw new BusinessException(ResultCode.DATA_NOT_FOUND, "父评论不存在或不属于此任务");
            }
        }

        if (comment.getIsInternal() == null) {
            comment.setIsInternal(false);
        }
        if (comment.getStatus() == null) {
            comment.setStatus(0); // 正常状态
        }

        taskCommentMapper.insert(comment);

        log.info("任务评论添加成功, commentId={}", comment.getId());
        return comment.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteTaskComment(final Long commentId, final Long userId) {
        log.info("删除任务评论, commentId={}, userId={}", commentId, userId);

        final TaskComment comment = taskCommentMapper.selectById(commentId);
        if (comment == null) {
            throw new BusinessException(com.promanage.common.domain.ResultCode.DATA_NOT_FOUND, "评论不存在");
        }

        // 只能删除自己的评论
        if (!comment.getAuthorId().equals(userId)) {
            throw new BusinessException(ResultCode.NO_PERMISSION, "只能删除自己的评论");
        }

        // 软删除
        comment.setStatus(1); // 已删除状态
        comment.setUpdaterId((long) userId);
        taskCommentMapper.updateById(comment);

        log.info("任务评论删除成功, commentId={}", commentId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateTaskComment(final TaskComment comment) {
        log.info("更新任务评论, commentId={}", comment.getId());

        final TaskComment existingComment = taskCommentMapper.selectById(comment.getId());
        if (existingComment == null) {
            throw new BusinessException(com.promanage.common.domain.ResultCode.DATA_NOT_FOUND, "评论不存在");
        }

        // 只能更新自己的评论
        if (!existingComment.getAuthorId().equals(comment.getUpdaterId())) {
            throw new BusinessException(ResultCode.NO_PERMISSION, "只能更新自己的评论");
        }

        taskCommentMapper.updateById(comment);

        log.info("任务评论更新成功, commentId={}", comment.getId());
    }

    @Override
    public TaskComment getTaskCommentById(final Long commentId) {
        log.debug("根据ID获取任务评论, commentId={}", commentId);
        return taskCommentMapper.selectById(commentId);
    }

    @Override
    public boolean hasTaskPermission(final Long taskId, final Long userId) {
        if (userId == null) {
            return false;
        }
        final Task task = taskMapper.selectById(taskId);
        if (task == null) {
            return false;
        }

        // 1. 任务的创建者、被指派人有权限
        if (task.getReporterId().equals(userId) ||
            (task.getAssigneeId() != null && task.getAssigneeId().equals(userId))) {
            return true;
        }

        // 2. 项目成员有权限
        if (projectMemberMapper != null) {
            final LambdaQueryWrapper<ProjectMember> memberWrapper = new LambdaQueryWrapper<>();
            memberWrapper.eq(ProjectMember::getProjectId, task.getProjectId())
                         .eq(ProjectMember::getUserId, userId)
                         .eq(ProjectMember::getStatus, 1) // 1 - 活动/启用
                         .eq(ProjectMember::getDeleted, false);
            if (projectMemberMapper.selectCount(memberWrapper) > 0) {
                return true;
            }
        }

        // 3. 项目所有者有权限
        final Project project = projectMapper.selectById(task.getProjectId());
        return project != null && userId.equals(project.getOwnerId());
    }


    @Override
    public boolean hasTaskViewPermission(final Long taskId, final Long userId) {
        return hasTaskPermission(taskId, userId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int batchUpdateTasks(final List<Long> taskIds, final Integer status, final Integer priority,
                               final Long assigneeId, final String tags, final Long userId) {
        return taskBatchHelper.batchUpdateTasks(taskIds, status, priority, assigneeId, tags, userId, this);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int batchDeleteTasks(final List<Long> taskIds, final Long userId) {
        return taskBatchHelper.batchDeleteTasks(taskIds, userId, this);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int batchAssignTasks(final List<Long> taskIds, final Long assigneeId, final Long userId) {
        return taskBatchHelper.batchAssignTasks(taskIds, assigneeId, userId, this);
    }

    @Override
    public PageResult<TaskActivity> listTaskActivities(final Long taskId, final Integer page, final Integer size) {
        log.debug("获取任务活动列表, taskId={}, page={}, size={}", taskId, page, size);
        validateTaskExists(taskId);
        final LambdaQueryWrapper<TaskActivity> wrapper = new LambdaQueryWrapper<TaskActivity>()
                .eq(TaskActivity::getTaskId, taskId)
                .orderByDesc(TaskActivity::getCreateTime);
        final IPage<TaskActivity> activityPage = taskActivityMapper.selectPage(new Page<>(page, size), wrapper);
        return PageResult.of(activityPage.getRecords(), activityPage.getTotal(), page, size);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long addTaskActivity(final TaskActivity activity) {
        log.info("添加任务活动, taskId={}, activityType={}", activity.getTaskId(), activity.getActivityType());
        validateTaskExists(activity.getTaskId());
        taskActivityMapper.insert(activity);
        return activity.getId();
    }

    @Override
    public List<TaskAttachment> listTaskAttachments(final Long taskId) {
        log.debug("获取任务附件列表, taskId={}", taskId);
        validateTaskExists(taskId);
        final LambdaQueryWrapper<TaskAttachment> wrapper = new LambdaQueryWrapper<TaskAttachment>()
                .eq(TaskAttachment::getTaskId, taskId)
                .eq(TaskAttachment::getDeleted, false)
                .orderByDesc(TaskAttachment::getCreateTime);
        return taskAttachmentMapper.selectList(wrapper);
    }

    @Override
    public List<TaskAttachment> listTaskAttachments(final Long taskId, final Long userId) {
        log.debug("获取任务附件列表（权限校验）, taskId={}, userId={}", taskId, userId);
        validateTaskAccess(taskId, userId);
        return listTaskAttachments(taskId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long addTaskAttachment(final TaskAttachment attachment) {
        log.info("添加任务附件, taskId={}, fileName={}", attachment.getTaskId(), attachment.getFileName());
        validateTaskExists(attachment.getTaskId());
        // 附件创建者(creatorId)在 insert 前尚未自动填充,回退使用 uploaderId 进行权限校验
        final Long accessUserId = attachment.getCreatorId() != null ? attachment.getCreatorId() : attachment.getUploaderId();
        validateTaskAccess(attachment.getTaskId(), accessUserId);
        taskAttachmentMapper.insert(attachment);
        recordTaskActivity(attachment.getTaskId(), attachment.getCreatorId(), "ATTACHMENT_ADD", "添加了附件: " + attachment.getFileName());
        return attachment.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteTaskAttachment(final Long attachmentId, final Long userId) {
        log.info("删除任务附件, attachmentId={}, userId={}", attachmentId, userId);
        final TaskAttachment attachment = taskAttachmentMapper.selectById(attachmentId);
        if (attachment == null) {
            throw new BusinessException(com.promanage.common.domain.ResultCode.DATA_NOT_FOUND, "附件不存在");
        }
        validateTaskAccess(attachment.getTaskId(), userId);
        taskAttachmentMapper.deleteById(attachmentId);
        recordTaskActivity(attachment.getTaskId(), userId, "ATTACHMENT_DELETE", "删除了附件: " + attachment.getFileName());
    }

    @Override
    public List<TaskCheckItem> listTaskCheckItems(final Long taskId) {
        log.debug("获取任务检查项列表, taskId={}", taskId);
        validateTaskExists(taskId);
        final LambdaQueryWrapper<TaskCheckItem> wrapper = new LambdaQueryWrapper<TaskCheckItem>()
                .eq(TaskCheckItem::getTaskId, taskId)
                .orderByAsc(TaskCheckItem::getSortOrder);
        return taskCheckItemMapper.selectList(wrapper);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long addTaskCheckItem(final TaskCheckItem checkItem) {
        log.info("添加任务检查项, taskId={}, content={}", checkItem.getTaskId(), checkItem.getContent());
        validateTaskExists(checkItem.getTaskId());
        taskCheckItemMapper.insert(checkItem);
        return checkItem.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateTaskCheckItem(final TaskCheckItem checkItem) {
        log.info("更新任务检查项, checkItemId={}", checkItem.getId());
        final TaskCheckItem existingCheckItem = taskCheckItemMapper.selectById(checkItem.getId());
        if (existingCheckItem == null) {
            throw new BusinessException(com.promanage.common.domain.ResultCode.DATA_NOT_FOUND, "检查项不存在");
        }
        validateTaskAccess(existingCheckItem.getTaskId(), checkItem.getUpdaterId());
        taskCheckItemMapper.updateById(checkItem);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteTaskCheckItem(final Long checkItemId, final Long userId) {
        log.info("删除任务检查项, checkItemId={}, userId={}", checkItemId, userId);
        final TaskCheckItem checkItem = taskCheckItemMapper.selectById(checkItemId);
        if (checkItem == null) {
            throw new BusinessException(com.promanage.common.domain.ResultCode.DATA_NOT_FOUND, "检查项不存在");
        }
        validateTaskAccess(checkItem.getTaskId(), userId);
        taskCheckItemMapper.deleteById(checkItemId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void associateDocument(final Long taskId, final Long documentId, final Long userId) {
        log.info("关联文档到任务, taskId={}, documentId={}, userId={}", taskId, documentId, userId);
        validateTaskExists(taskId);
        validateTaskAccess(taskId, userId);
        final Document document = documentMapper.selectById(documentId);
        if (document == null || Boolean.TRUE.equals(document.getDeleted())) {
            throw new BusinessException(com.promanage.common.domain.ResultCode.DATA_NOT_FOUND, "文档不存在");
        }
        final Task task = taskMapper.selectById(taskId);
        final String currentIds = task.getDocumentIds();
        if (currentIds == null || currentIds.isEmpty()) {
            task.setDocumentIds(String.valueOf(documentId));
        } else {
            final String[] ids = currentIds.split(",");
            for (final String id : ids) {
                if (id.trim().equals(String.valueOf(documentId))) {
                    return;
                }
            }
            task.setDocumentIds(currentIds + "," + documentId);
        }
        task.setUpdaterId((long) userId);
        taskMapper.updateById(task);
        recordTaskActivity(taskId, userId, "ASSOCIATE_DOC", "关联了文档: " + document.getTitle());
    }

    @Override
    public List<Document> listAssociatedDocuments(final Long taskId) {
        log.debug("获取任务关联文档列表, taskId={}", taskId);
        final Task task = taskMapper.selectById(taskId);
        if (task == null || task.getDocumentIds() == null || task.getDocumentIds().isEmpty()) {
            return new ArrayList<>();
        }
        final String[] ids = task.getDocumentIds().split(",");
        final List<Long> documentIds = new ArrayList<>();
        for (final String id : ids) {
            try {
                documentIds.add(Long.parseLong(id.trim()));
            } catch (Exception e) {
                log.warn("解析文档ID失败: {}", id);
            }
        }
        if (documentIds.isEmpty()) {
            return new ArrayList<>();
        }
        return documentMapper.selectList(new LambdaQueryWrapper<Document>()
                .in(Document::getId, documentIds)
                .eq(Document::getDeleted, false));
    }

    @Override
    public int countTaskAttachments(final Long taskId) {
        return taskAttachmentMapper.countByTaskId(taskId);
    }

    @Override
    public int countCommentReplies(final Long commentId) {
        return taskCommentMapper.countReplies(commentId);
    }

    // 辅助方法

    private void validateProjectAccess(final Long projectId) {
        final Project project = projectMapper.selectById(projectId);
        if (project == null || project.getDeleted()) {
            throw new BusinessException(com.promanage.common.domain.ResultCode.DATA_NOT_FOUND, "项目不存在");
        }
    }

    private void validateTaskExists(final Long taskId) {
        final Task task = taskMapper.selectById(taskId);
        if (task == null || task.getDeleted()) {
            throw new BusinessException(com.promanage.common.domain.ResultCode.DATA_NOT_FOUND, "任务不存在");
        }
    }

    private void validateTaskAccess(final Long taskId, final Long userId) {
        if (!hasTaskPermission(taskId, userId)) {
            throw new BusinessException(com.promanage.common.domain.ResultCode.FORBIDDEN, "没有权限操作此任务");
        }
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

    private void recordTaskActivity(final Long taskId, final Long userId, final String type, final String content) {
        final TaskActivity activity = new TaskActivity();
        activity.setTaskId(taskId);
        activity.setUserId(userId);
        activity.setActivityType(type);
        activity.setContent(content);
        activity.setCreateTime(java.time.LocalDateTime.now());
        taskActivityMapper.insert(activity);
    }

    private String getStatusName(final Integer status) {
        switch (status) {
            case 0: return "待办";
            case 1: return "进行中";
            case 2: return "审核中";
            case 3: return "已完成";
            case 4: return "已取消";
            case 5: return "已阻塞";
            default: return "未知";
        }
    }

    private boolean wouldCreateCircularDependency(final Long taskId, final Long dependencyTaskId) {
        return hasTransitiveDependency(dependencyTaskId, taskId);
    }

    private boolean hasTransitiveDependency(final Long fromTask, final Long toTask) {
        final List<Long> prerequisites = taskDependencyMapper.findPrerequisiteTaskIds(fromTask);
        if (prerequisites.contains(toTask)) {
            return true;
        }
        for (final Long prerequisite : prerequisites) {
            if (hasTransitiveDependency(prerequisite, toTask)) {
                return true;
            }
        }
        return false;
    }

    private void triggerIndexTask(final Task task) {
        if (task == null || task.getId() == null) {
            return;
        }
        try {
            searchIndexingService.indexTask(task);
        } catch (Exception e) {
            log.warn("Search index update skipped for task id={}, error={}", task.getId(), e.getMessage());
            log.debug("Search index update exception stack trace", e);
        }
    }

    private void triggerDeleteTask(final Long taskId) {
        if (taskId == null) {
            return;
        }
        try {
            searchIndexingService.deleteTask(taskId);
        } catch (Exception e) {
            log.warn("Search index delete skipped for task id={}, error={}", taskId, e.getMessage());
            log.debug("Search index delete exception stack trace", e);
        }
    }
}
