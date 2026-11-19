package com.promanage.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.promanage.common.result.PageResult;
import com.promanage.common.domain.ResultCode;
import com.promanage.common.exception.BusinessException;
import com.promanage.dto.TaskTimeTrackingDTO;
import com.promanage.service.ITaskTimeTrackingService;
import com.promanage.service.ITaskService;
import com.promanage.service.entity.Task;
import com.promanage.service.entity.TaskTimeTracking;
import com.promanage.service.mapper.TaskTimeTrackingMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;

/**
 * <p>
 * 任务时间追踪服务实现类
 * </p>
 *
 * @author ProManage Team
 * @since 2025-10-05
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class TaskTimeTrackingServiceImpl extends ServiceImpl<TaskTimeTrackingMapper, TaskTimeTracking>
        implements ITaskTimeTrackingService {

    private final ITaskService taskService;

    @Override
    public PageResult<TaskTimeTrackingDTO> listTimeTracking(final Long taskId, final Long userId, final Long projectId, 
                                                          final Integer status, final LocalDate startDate, final LocalDate endDate,
                                                          final Integer page, final Integer size) {
        log.info("查询任务时间追踪记录: taskId={}, userId={}, projectId={}, status={}, startDate={}, endDate={}, page={}, size={}", 
                taskId, userId, projectId, status, startDate, endDate, page, size);

        final LambdaQueryWrapper<TaskTimeTracking> wrapper = new LambdaQueryWrapper<>();
        
        if (taskId != null) {
            wrapper.eq(TaskTimeTracking::getTaskId, taskId);
        }
        if (userId != null) {
            wrapper.eq(TaskTimeTracking::getUserId, userId);
        }
        if (status != null) {
            wrapper.eq(TaskTimeTracking::getStatus, status);
        }
        if (startDate != null) {
            wrapper.ge(TaskTimeTracking::getWorkDate, startDate);
        }
        if (endDate != null) {
            wrapper.le(TaskTimeTracking::getWorkDate, endDate);
        }
        
        // 如果指定了项目ID，需要关联查询任务表
        if (projectId != null) {
            // SP-3 R5: 仅查任务 ID(避免 listTasks(10000) OOM)
            final List<Long> taskIds = taskService.findTaskIdsByProject(projectId);

            if (taskIds.isEmpty()) {
                return PageResult.of(List.of(), 0L, page, size);
            }
            wrapper.in(TaskTimeTracking::getTaskId, taskIds);
        }
        
        wrapper.orderByDesc(TaskTimeTracking::getCreateTime);
        
        final IPage<TaskTimeTracking> pageResult = page(new Page<>(page, size), wrapper);
        
        final List<TaskTimeTrackingDTO> dtoList = pageResult.getRecords().stream()
                .map(this::convertToDTO)
                .collect(Collectors.toList());
        
        return PageResult.of(dtoList, pageResult.getTotal(), page, size);
    }

    @Override
    public List<TaskTimeTrackingDTO> getTimeTrackingByTaskId(final Long taskId) {
        log.info("根据任务ID获取时间追踪记录: taskId={}", taskId);
        
        final LambdaQueryWrapper<TaskTimeTracking> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(TaskTimeTracking::getTaskId, taskId);
        wrapper.orderByDesc(TaskTimeTracking::getCreateTime);
        
        final List<TaskTimeTracking> list = list(wrapper);
        return list.stream().map(this::convertToDTO).collect(Collectors.toList());
    }

    @Override
    public List<TaskTimeTrackingDTO> getTimeTrackingByUserId(final Long userId, final LocalDate startDate, final LocalDate endDate) {
        log.info("根据用户ID获取时间追踪记录: userId={}, startDate={}, endDate={}", userId, startDate, endDate);
        
        final LambdaQueryWrapper<TaskTimeTracking> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(TaskTimeTracking::getUserId, userId);
        
        if (startDate != null) {
            wrapper.ge(TaskTimeTracking::getWorkDate, startDate);
        }
        if (endDate != null) {
            wrapper.le(TaskTimeTracking::getWorkDate, endDate);
        }
        
        wrapper.orderByDesc(TaskTimeTracking::getCreateTime);
        
        final List<TaskTimeTracking> list = list(wrapper);
        return list.stream().map(this::convertToDTO).collect(Collectors.toList());
    }

    @Override
    public TaskTimeTrackingDTO getTimeTrackingById(final Long id) {
        log.info("根据ID获取时间追踪记录: id={}", id);
        
        final TaskTimeTracking timeTracking = getById(id);
        if (timeTracking == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "时间追踪记录不存在");
        }
        
        return convertToDTO(timeTracking);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long createTimeTracking(final TaskTimeTrackingDTO timeTrackingDTO) {
        log.info("创建时间追踪记录: taskId={}, userId={}", timeTrackingDTO.getTaskId(), timeTrackingDTO.getUserId());
        
        // 验证任务是否存在
        final Task task = taskService.getTaskById(timeTrackingDTO.getTaskId());
        if (task == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "任务不存在");
        }
        
        // 验证工作日期不能为空
        if (timeTrackingDTO.getWorkDate() == null) {
            timeTrackingDTO.setWorkDate(LocalDate.now());
        }
        
        final TaskTimeTracking timeTracking = new TaskTimeTracking();
        BeanUtils.copyProperties(timeTrackingDTO, timeTracking);
        timeTracking.setStatus(0); // 默认未开始
        timeTracking.setCreateTime(LocalDateTime.now());
        timeTracking.setUpdateTime(LocalDateTime.now());
        
        save(timeTracking);
        return timeTracking.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean updateTimeTracking(final Long id, final TaskTimeTrackingDTO timeTrackingDTO) {
        log.info("更新时间追踪记录: id={}", id);
        
        final TaskTimeTracking existing = getById(id);
        if (existing == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "时间追踪记录不存在");
        }
        
        BeanUtils.copyProperties(timeTrackingDTO, existing);
        existing.setId(id);
        existing.setUpdateTime(LocalDateTime.now());
        
        return updateById(existing);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean deleteTimeTracking(final Long id) {
        log.info("删除时间追踪记录: id={}", id);
        
        final TaskTimeTracking existing = getById(id);
        if (existing == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "时间追踪记录不存在");
        }
        
        // 检查是否为进行中的状态，如果是则不允许删除
        if (existing.getStatus() == 1) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "进行中的时间追踪记录不能删除");
        }
        
        return removeById(id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long startTimeTracking(final Long taskId, final Long userId, final String workDescription) {
        log.info("开始任务计时: taskId={}, userId={}", taskId, userId);
        
        // 验证任务是否存在
        final Task task = taskService.getTaskById(taskId);
        if (task == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "任务不存在");
        }
        
        // 检查是否有进行中的计时
        final LambdaQueryWrapper<TaskTimeTracking> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(TaskTimeTracking::getTaskId, taskId);
        wrapper.eq(TaskTimeTracking::getUserId, userId);
        wrapper.eq(TaskTimeTracking::getStatus, 1); // 进行中
        final TaskTimeTracking existing = getOne(wrapper);
        
        if (existing != null) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "该任务已有进行中的计时");
        }
        
        final TaskTimeTracking timeTracking = new TaskTimeTracking();
        timeTracking.setTaskId(taskId);
        timeTracking.setUserId(userId);
        timeTracking.setWorkDescription(workDescription);
        timeTracking.setWorkDate(LocalDate.now());
        timeTracking.setStartTime(LocalDateTime.now());
        timeTracking.setStatus(1); // 进行中
        timeTracking.setCreateTime(LocalDateTime.now());
        timeTracking.setUpdateTime(LocalDateTime.now());
        
        save(timeTracking);
        return timeTracking.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean endTimeTracking(final Long id) {
        log.info("结束任务计时: id={}", id);
        
        final TaskTimeTracking timeTracking = getById(id);
        if (timeTracking == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "时间追踪记录不存在");
        }
        
        if (timeTracking.getStatus() != 1) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "只能结束进行中的计时");
        }
        
        final LocalDateTime endTime = LocalDateTime.now();
        timeTracking.setEndTime(endTime);
        timeTracking.setStatus(2); // 已完成
        timeTracking.setUpdateTime(endTime);
        
        // 计算实际工时
        if (timeTracking.getStartTime() != null) {
            final long minutes = java.time.Duration.between(timeTracking.getStartTime(), endTime).toMinutes();
            timeTracking.setActualHours(minutes / 60.0);
        }
        
        return updateById(timeTracking);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean pauseTimeTracking(final Long id) {
        log.info("暂停任务计时: id={}", id);
        
        final TaskTimeTracking timeTracking = getById(id);
        if (timeTracking == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "时间追踪记录不存在");
        }
        
        if (timeTracking.getStatus() != 1) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "只能暂停进行中的计时");
        }
        
        timeTracking.setStatus(3); // 已暂停
        timeTracking.setUpdateTime(LocalDateTime.now());
        
        return updateById(timeTracking);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean resumeTimeTracking(final Long id) {
        log.info("恢复任务计时: id={}", id);
        
        final TaskTimeTracking timeTracking = getById(id);
        if (timeTracking == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "时间追踪记录不存在");
        }
        
        if (timeTracking.getStatus() != 3) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "只能恢复已暂停的计时");
        }
        
        timeTracking.setStatus(1); // 进行中
        timeTracking.setUpdateTime(LocalDateTime.now());
        
        return updateById(timeTracking);
    }

    @Override
    public Double getTotalHoursByTask(final Long taskId) {
        log.info("获取任务总工时: taskId={}", taskId);
        
        final LambdaQueryWrapper<TaskTimeTracking> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(TaskTimeTracking::getTaskId, taskId);
        wrapper.eq(TaskTimeTracking::getStatus, 2); // 只统计已完成的记录
        
        final List<TaskTimeTracking> list = list(wrapper);
        return list.stream()
                .mapToDouble(t -> t.getActualHours() != null ? t.getActualHours() : 0.0)
                .sum();
    }

    @Override
    public Double getTotalHoursByUser(final Long userId, final LocalDate startDate, final LocalDate endDate) {
        log.info("获取用户在指定时间范围内的总工时: userId={}, startDate={}, endDate={}", userId, startDate, endDate);
        
        final LambdaQueryWrapper<TaskTimeTracking> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(TaskTimeTracking::getUserId, userId);
        wrapper.eq(TaskTimeTracking::getStatus, 2); // 只统计已完成的记录
        
        if (startDate != null) {
            wrapper.ge(TaskTimeTracking::getWorkDate, startDate);
        }
        if (endDate != null) {
            wrapper.le(TaskTimeTracking::getWorkDate, endDate);
        }
        
        final List<TaskTimeTracking> list = list(wrapper);
        return list.stream()
                .mapToDouble(t -> t.getActualHours() != null ? t.getActualHours() : 0.0)
                .sum();
    }

    @Override
    public Double getTotalHoursByProject(final Long projectId) {
        log.info("获取项目总工时: projectId={}", projectId);

        // SP-3 R5: 仅查任务 ID(避免 listTasks(10000) OOM)
        final List<Long> taskIds = taskService.findTaskIdsByProject(projectId);

        if (taskIds.isEmpty()) {
            return 0.0;
        }

        // 获取这些任务的时间追踪记录
        final LambdaQueryWrapper<TaskTimeTracking> wrapper = new LambdaQueryWrapper<>();
        wrapper.in(TaskTimeTracking::getTaskId, taskIds);
        wrapper.eq(TaskTimeTracking::getStatus, 2); // 只统计已完成的记录

        final List<TaskTimeTracking> list = list(wrapper);
        return list.stream()
                .mapToDouble(t -> t.getActualHours() != null ? t.getActualHours() : 0.0)
                .sum();
    }

    /**
     * 转换为DTO
     */
    private TaskTimeTrackingDTO convertToDTO(final TaskTimeTracking timeTracking) {
        final TaskTimeTrackingDTO dto = new TaskTimeTrackingDTO();
        BeanUtils.copyProperties(timeTracking, dto);
        
        // 查询任务信息
        final Task task = taskService.getTaskById(timeTracking.getTaskId());
        if (task != null) {
            dto.setTaskName(task.getTitle());
            dto.setProjectId(task.getProjectId());
            
            // 查询项目信息
            // 这里可以添加项目查询逻辑，但由于当前没有项目服务注入，暂时留空
            // dto.setProjectName(project.getName());
        }
        
        return dto;
    }
}

