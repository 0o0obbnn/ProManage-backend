package com.promanage.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.promanage.common.result.PageResult;
import com.promanage.dto.TaskTimeTrackingDTO;
import com.promanage.service.entity.Task;
import com.promanage.service.entity.TaskTimeTracking;
import com.promanage.service.mapper.TaskTimeTrackingMapper;
import com.promanage.service.service.ITaskService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * TaskTimeTrackingServiceImpl 单元测试
 *
 * 测试策略:
 * - Given/When/Then 结构
 * - shouldBehavior_whenScenario_expectedResult() 命名
 * - 覆盖正常路径、边界条件、异常情况
 */
@DisplayName("任务时间追踪服务测试")
class TaskTimeTrackingServiceImplTest {

    @Mock
    private TaskTimeTrackingMapper taskTimeTrackingMapper;

    @Mock
    private ITaskService taskService;

    @InjectMocks
    private TaskTimeTrackingServiceImpl timeTrackingService;

    @BeforeEach
    void setUp() {
        // MockitoAnnotations.openMocks(this) is handled by @ExtendWith in base test class if exists
        // For standalone, we need to initialize mocks
        org.mockito.MockitoAnnotations.openMocks(this);
        ReflectionTestUtils.setField(timeTrackingService, "baseMapper", taskTimeTrackingMapper);
    }

    /**
     * M6: listTimeTracking(projectId) - 项目任务时间追踪查询
     * Given: 项目有多个任务，部分任务有时间追踪记录
     * When: 按项目ID查询时间追踪
     * Then: 返回该项目下所有任务的时间追踪记录
     */
    @Test
    @DisplayName("shouldReturnTimeEntries_whenProjectHasTasks")
    void shouldReturnTimeEntries_whenProjectHasTasks() {
        // Given: 项目有3个任务，其中2个有时间追踪记录
        Long projectId = 1L;

        Task task1 = new Task();
        task1.setId(101L);
        task1.setProjectId(projectId);
        task1.setTitle("Task 1");

        Task task2 = new Task();
        task2.setId(102L);
        task2.setProjectId(projectId);
        task2.setTitle("Task 2");

        Task task3 = new Task();
        task3.setId(103L);
        task3.setProjectId(projectId);
        task3.setTitle("Task 3");

        List<Task> projectTasks = List.of(task1, task2, task3);

        TaskTimeTracking tracking1 = new TaskTimeTracking();
        tracking1.setId(1L);
        tracking1.setTaskId(101L);
        tracking1.setUserId(1L);
        tracking1.setActualHours(4.0);
        tracking1.setStatus(2);
        tracking1.setWorkDate(LocalDate.now());

        TaskTimeTracking tracking2 = new TaskTimeTracking();
        tracking2.setId(2L);
        tracking2.setTaskId(102L);
        tracking2.setUserId(2L);
        tracking2.setActualHours(6.0);
        tracking2.setStatus(2);
        tracking2.setWorkDate(LocalDate.now());

        // Mock taskService to return project tasks
        when(taskService.getTaskById(101L)).thenReturn(task1);
        when(taskService.getTaskById(102L)).thenReturn(task2);
        when(taskService.getTaskById(103L)).thenReturn(task3);

        when(taskService.listTasks(projectId, 1, 10000, null, null, null, null))
                .thenReturn(PageResult.of(projectTasks, (long) projectTasks.size(), 1, 10000));

        // Mock time tracking mapper to return tracking records
        when(taskTimeTrackingMapper.selectList(any(LambdaQueryWrapper.class)))
                .thenReturn(List.of(tracking1, tracking2));

        // Mock page result
        Page<TaskTimeTracking> pageResult = new Page<>(1, 10);
        pageResult.setRecords(List.of(tracking1, tracking2));
        pageResult.setTotal(2);

        when(taskTimeTrackingMapper.selectPage(any(Page.class), any(LambdaQueryWrapper.class)))
                .thenReturn(pageResult);

        // When: 按项目查询时间追踪
        PageResult<TaskTimeTrackingDTO> result = timeTrackingService.listTimeTracking(
                null, null, projectId, null, null, null, 1, 10
        );

        // Then: 验证返回结果
        assertThat(result.getList()).hasSize(2);
        assertThat(result.getTotal()).isEqualTo(2);
        assertThat(result.getList().get(0).getTaskId()).isEqualTo(101L);
        assertThat(result.getList().get(1).getTaskId()).isEqualTo(102L);
        verify(taskService).listTasks(projectId, 1, 10000, null, null, null, null);
    }

    /**
     * M7: getTotalHoursByProject() - 项目总工时统计
     * Given: 项目有多个任务，包含已完成的时间追踪记录
     * When: 计算项目总工时
     * Then: 返回所有已完成记录的工时总和
     */
    @Test
    @DisplayName("shouldReturnTotalHours_whenProjectHasTrackedTime")
    void shouldReturnTotalHours_whenProjectHasTrackedTime() {
        // Given: 项目有任务和工时记录
        Long projectId = 1L;

        Task task1 = new Task();
        task1.setId(201L);
        task1.setProjectId(projectId);

        Task task2 = new Task();
        task2.setId(202L);
        task2.setProjectId(projectId);

        List<Task> projectTasks = List.of(task1, task2);

        TaskTimeTracking tracking1 = new TaskTimeTracking();
        tracking1.setId(1L);
        tracking1.setTaskId(201L);
        tracking1.setActualHours(8.0);
        tracking1.setStatus(2); // 已完成

        TaskTimeTracking tracking2 = new TaskTimeTracking();
        tracking2.setId(2L);
        tracking2.setTaskId(201L);
        tracking2.setActualHours(4.5);
        tracking2.setStatus(2); // 已完成

        TaskTimeTracking tracking3 = new TaskTimeTracking();
        tracking3.setId(3L);
        tracking3.setTaskId(202L);
        tracking3.setActualHours(6.0);
        tracking3.setStatus(2); // 已完成

        when(taskService.listTasks(projectId, 1, 10000, null, null, null, null))
                .thenReturn(PageResult.of(projectTasks, (long) projectTasks.size(), 1, 10000));

        // Mock time tracking mapper
        when(taskTimeTrackingMapper.selectList(any(LambdaQueryWrapper.class)))
                .thenReturn(List.of(tracking1, tracking2, tracking3));

        // When: 计算项目总工时
        Double totalHours = timeTrackingService.getTotalHoursByProject(projectId);

        // Then: 只统计已完成的记录 (8.0 + 4.5 + 6.0 = 18.5)
        assertThat(totalHours).isEqualTo(18.5);

        verify(taskService).listTasks(projectId, 1, 10000, null, null, null, null);
    }

    /**
     * 边界测试: 项目无任务时返回空
     * Given: 项目没有任务
     * When: 按项目查询时间追踪或计算总工时
     * Then: 返回空列表或0工时
     */
    @Test
    @DisplayName("shouldReturnEmpty_whenProjectHasNoTasks")
    void shouldReturnEmpty_whenProjectHasNoTasks() {
        // Given: 项目没有任务
        Long projectId = 999L;
        List<Task> emptyTasks = List.of();

        when(taskService.listTasks(projectId, 1, 10000, null, null, null, null))
                .thenReturn(PageResult.of(emptyTasks, 0L, 1, 10000));

        // When: 查询时间追踪
        PageResult<TaskTimeTrackingDTO> listResult = timeTrackingService.listTimeTracking(
                null, null, projectId, null, null, null, 1, 10
        );

        // When: 计算总工时
        Double totalHours = timeTrackingService.getTotalHoursByProject(projectId);

        // Then: 验证结果为空
        assertThat(listResult.getList()).isEmpty();
        assertThat(listResult.getTotal()).isZero();
        assertThat(totalHours).isZero();

        verify(taskService, times(2)).listTasks(projectId, 1, 10000, null, null, null, null);
    }

    /**
     * 边界测试: 项目有任务但无工时记录
     * Given: 项目有任务但没有时间追踪记录
     * When: 按项目查询时间追踪或计算总工时
     * Then: 返回空列表或0工时
     */
    @Test
    @DisplayName("shouldReturnEmpty_whenProjectHasTasksButNoTracking")
    void shouldReturnEmpty_whenProjectHasTasksButNoTracking() {
        // Given: 项目有任务但没有工时记录
        Long projectId = 1L;

        Task task1 = new Task();
        task1.setId(301L);
        task1.setProjectId(projectId);

        List<Task> projectTasks = List.of(task1);

        when(taskService.listTasks(projectId, 1, 10000, null, null, null, null))
                .thenReturn(PageResult.of(projectTasks, (long) projectTasks.size(), 1, 10000));

        // Mock time tracking to return empty list
        when(taskTimeTrackingMapper.selectList(any(LambdaQueryWrapper.class))).thenReturn(List.of());

        Page<TaskTimeTracking> emptyPage = new Page<>(1, 10);
        when(taskTimeTrackingMapper.selectPage(any(Page.class), any(LambdaQueryWrapper.class)))
                .thenReturn(emptyPage);

        // When: 查询时间追踪
        PageResult<TaskTimeTrackingDTO> listResult = timeTrackingService.listTimeTracking(
                null, null, projectId, null, null, null, 1, 10
        );

        // When: 计算总工时
        Double totalHours = timeTrackingService.getTotalHoursByProject(projectId);

        // Then: 验证结果为空
        assertThat(listResult.getList()).isEmpty();
        assertThat(totalHours).isZero();
    }
}
