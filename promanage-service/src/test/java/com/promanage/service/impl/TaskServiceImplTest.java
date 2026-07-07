package com.promanage.service.impl;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.promanage.common.result.PageResult;
import com.promanage.common.exception.BusinessException;
import com.promanage.service.entity.*;
import com.promanage.service.mapper.*;
import com.promanage.service.search.SearchIndexingService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class TaskServiceImplTest {

    @Mock
    private TaskMapper taskMapper;

    @Mock
    private TaskCommentMapper taskCommentMapper;

    @Mock
    private TaskDependencyMapper taskDependencyMapper;

    @Mock
    private ProjectMapper projectMapper;

    @Mock
    private UserMapper userMapper;

    @Mock
    private TaskActivityMapper taskActivityMapper;

    @Mock
    private TaskAttachmentMapper taskAttachmentMapper;

    @Mock
    private TaskCheckItemMapper taskCheckItemMapper;

    @Mock
    private DocumentMapper documentMapper;

    @Mock
    private SearchIndexingService searchIndexingService;

    @Mock
    private TaskBatchHelper taskBatchHelper;

    @InjectMocks
    private TaskServiceImpl taskService;

    @BeforeEach
    void setUp() {
        MockitoAnnotations.openMocks(this);
    }

    @Test
    void testCreateTask() {
        // Given
        Task task = new Task();
        task.setProjectId(1L);
        task.setTitle("Test Task");
        task.setReporterId(1L);

        Project project = new Project();
        project.setId(1L);
        project.setDeleted(false);
        project.setOwnerId(1L);

        when(projectMapper.selectById(1L)).thenReturn(project);
        when(taskMapper.insert((Task) any())).thenAnswer(invocation -> {
            Task t = invocation.getArgument(0);
            t.setId(1L);
            t.setCreateTime(LocalDateTime.now());
            return 1;
        });

        // When
        Long taskId = taskService.createTask(task);

        // Then
        assertNotNull(taskId);
        assertEquals(1L, taskId);
        verify(taskMapper, times(1)).insert((Task) any());
    }

    @Test
    void testListTaskActivities() {
        // Given
        Task task = new Task();
        task.setId(1L);
        task.setDeleted(false);
        task.setReporterId(1L);
        task.setAssigneeId(1L);

        TaskActivity activity1 = new TaskActivity();
        activity1.setId(1L);
        activity1.setTaskId(1L);
        activity1.setActivityType("CREATE");

        TaskActivity activity2 = new TaskActivity();
        activity2.setId(2L);
        activity2.setTaskId(1L);
        activity2.setActivityType("UPDATE");

        IPage<TaskActivity> page = new Page<>(1, 10);
        page.setRecords(Arrays.asList(activity1, activity2));
        page.setTotal(2L);

        when(taskMapper.selectById(1L)).thenReturn(task);
        when(taskActivityMapper.selectPage(any(Page.class), any())).thenAnswer(invocation -> page);

        // When
        PageResult<TaskActivity> result = taskService.listTaskActivities(1L, 1, 10);

        // Then
        assertNotNull(result);
        assertEquals(2, result.getTotal());
        assertEquals(2, result.getList().size());
        verify(taskActivityMapper, times(1)).selectPage(any(), any());
    }

    @Test
    void testAddTaskActivity() {
        // Given
        Task task = new Task();
        task.setId(1L);
        task.setDeleted(false);
        task.setReporterId(1L);
        task.setAssigneeId(1L);

        TaskActivity activity = new TaskActivity();
        activity.setTaskId(1L);
        activity.setActivityType("CREATE");
        activity.setContent("Task created");

        when(taskMapper.selectById(1L)).thenReturn(task);
        when(taskActivityMapper.insert((TaskActivity) any())).thenAnswer(invocation -> {
            TaskActivity a = invocation.getArgument(0);
            a.setId(1L);
            return 1;
        });

        // When
        Long activityId = taskService.addTaskActivity(activity);

        // Then
        assertNotNull(activityId);
        assertEquals(1L, activityId);
        verify(taskActivityMapper, times(1)).insert((TaskActivity) any());
    }

    @Test
    void testListTaskAttachments() {
        // Given
        Task task = new Task();
        task.setId(1L);
        task.setDeleted(false);
        task.setReporterId(1L);
        task.setAssigneeId(1L);

        TaskAttachment attachment1 = new TaskAttachment();
        attachment1.setId(1L);
        attachment1.setTaskId(1L);
        attachment1.setFileName("file1.txt");

        TaskAttachment attachment2 = new TaskAttachment();
        attachment2.setId(2L);
        attachment2.setTaskId(1L);
        attachment2.setFileName("file2.txt");

        when(taskMapper.selectById(1L)).thenReturn(task);
        when(taskAttachmentMapper.selectList(any())).thenReturn(Arrays.asList(attachment1, attachment2));

        // When
        List<TaskAttachment> attachments = taskService.listTaskAttachments(1L);

        // Then
        assertNotNull(attachments);
        assertEquals(2, attachments.size());
        verify(taskAttachmentMapper, times(1)).selectList(any());
    }

    @Test
    void testAddTaskAttachment() {
        // Given
        Task task = new Task();
        task.setId(1L);
        task.setDeleted(false);
        task.setReporterId(1L);
        task.setAssigneeId(1L);

        TaskAttachment attachment = new TaskAttachment();
        attachment.setTaskId(1L);
        attachment.setFileName("test.txt");
        attachment.setFileSize(1024L);
        attachment.setCreatorId(1L); // 必须设置操作人以满足权限校验

        when(taskMapper.selectById(1L)).thenReturn(task);
        when(taskAttachmentMapper.insert((TaskAttachment) any())).thenAnswer(invocation -> {
            TaskAttachment a = invocation.getArgument(0);
            a.setId(1L);
            return 1;
        });

        // When
        Long attachmentId = taskService.addTaskAttachment(attachment);

        // Then
        assertNotNull(attachmentId);
        assertEquals(1L, attachmentId);
        verify(taskAttachmentMapper, times(1)).insert((TaskAttachment) any());
    }

    @Test
    void testAddTaskAttachment_Forbidden() {
        // Given
        Task task = new Task();
        task.setId(1L);
        task.setDeleted(false);
        task.setReporterId(1L);
        task.setAssigneeId(1L);

        TaskAttachment attachment = new TaskAttachment();
        attachment.setTaskId(1L);
        attachment.setFileName("test.txt");
        attachment.setFileSize(1024L);
        attachment.setCreatorId(2L); // 无权限的外部用户

        when(taskMapper.selectById(1L)).thenReturn(task);

        // When & Then
        assertThrows(BusinessException.class, () -> {
            taskService.addTaskAttachment(attachment);
        }, "没有权限操作此任务");
    }

    @Test
    void testListTaskAttachments_WithPermission() {
        // Given
        Task task = new Task();
        task.setId(1L);
        task.setDeleted(false);
        task.setReporterId(1L);
        task.setAssigneeId(1L);

        TaskAttachment attachment1 = new TaskAttachment();
        attachment1.setId(1L);
        attachment1.setTaskId(1L);
        attachment1.setFileName("file1.txt");

        when(taskMapper.selectById(1L)).thenReturn(task);
        when(taskAttachmentMapper.selectList(any())).thenReturn(Arrays.asList(attachment1));

        // When
        List<TaskAttachment> result = taskService.listTaskAttachments(1L, 1L); // 传入有权限的userId

        // Then
        assertNotNull(result);
        assertEquals(1, result.size());
    }

    @Test
    void testListTaskAttachments_Forbidden() {
        // Given
        Task task = new Task();
        task.setId(1L);
        task.setDeleted(false);
        task.setReporterId(1L);
        task.setAssigneeId(1L);

        when(taskMapper.selectById(1L)).thenReturn(task);

        // When & Then
        assertThrows(BusinessException.class, () -> {
            taskService.listTaskAttachments(1L, 2L); // 传入无权限的userId
        }, "没有权限操作此任务");
    }

    @Test
    void testDeleteTaskAttachment() {
        // Given
        Task task = new Task();
        task.setId(1L);
        task.setDeleted(false);
        task.setReporterId(1L);
        task.setAssigneeId(1L);

        TaskAttachment attachment = new TaskAttachment();
        attachment.setId(1L);
        attachment.setTaskId(1L);
        attachment.setDeleted(false);

        when(taskAttachmentMapper.selectById(1L)).thenReturn(attachment);
        when(taskMapper.selectById(1L)).thenReturn(task);
        when(taskAttachmentMapper.deleteById(1L)).thenReturn(1);

        // When
        taskService.deleteTaskAttachment(1L, 1L);

        // Then
        verify(taskAttachmentMapper, times(1)).deleteById(1L);
    }

    @Test
    void testListTaskCheckItems() {
        // Given
        Task task = new Task();
        task.setId(1L);
        task.setDeleted(false);
        task.setReporterId(1L);
        task.setAssigneeId(1L);

        TaskCheckItem checkItem1 = new TaskCheckItem();
        checkItem1.setId(1L);
        checkItem1.setTaskId(1L);
        checkItem1.setContent("Check item 1");

        TaskCheckItem checkItem2 = new TaskCheckItem();
        checkItem2.setId(2L);
        checkItem2.setTaskId(1L);
        checkItem2.setContent("Check item 2");

        when(taskMapper.selectById(1L)).thenReturn(task);
        when(taskCheckItemMapper.selectList(any())).thenReturn(Arrays.asList(checkItem1, checkItem2));

        // When
        List<TaskCheckItem> checkItems = taskService.listTaskCheckItems(1L);

        // Then
        assertNotNull(checkItems);
        assertEquals(2, checkItems.size());
        verify(taskCheckItemMapper, times(1)).selectList(any());
    }

    @Test
    void testAddTaskCheckItem() {
        // Given
        Task task = new Task();
        task.setId(1L);
        task.setDeleted(false);
        task.setReporterId(1L);
        task.setAssigneeId(1L);

        TaskCheckItem checkItem = new TaskCheckItem();
        checkItem.setTaskId(1L);
        checkItem.setContent("Check item");

        when(taskMapper.selectById(1L)).thenReturn(task);
        when(taskCheckItemMapper.insert((TaskCheckItem) any())).thenAnswer(invocation -> {
            TaskCheckItem ci = invocation.getArgument(0);
            ci.setId(1L);
            return 1;
        });

        // When
        Long checkItemId = taskService.addTaskCheckItem(checkItem);

        // Then
        assertNotNull(checkItemId);
        assertEquals(1L, checkItemId);
        verify(taskCheckItemMapper, times(1)).insert((TaskCheckItem) any());
    }

    @Test
    void testUpdateTaskCheckItem() {
        // Given
        Task task = new Task();
        task.setId(1L);
        task.setDeleted(false);
        task.setReporterId(1L);
        task.setAssigneeId(1L);

        TaskCheckItem existingCheckItem = new TaskCheckItem();
        existingCheckItem.setId(1L);
        existingCheckItem.setTaskId(1L);

        TaskCheckItem checkItem = new TaskCheckItem();
        checkItem.setId(1L);
        checkItem.setTaskId(1L);
        checkItem.setContent("Updated check item");
        checkItem.setUpdaterId(1L);

        when(taskCheckItemMapper.selectById(1L)).thenReturn(existingCheckItem);
        when(taskMapper.selectById(1L)).thenReturn(task);
        when(taskCheckItemMapper.updateById((TaskCheckItem) any())).thenReturn(1);

        // When
        taskService.updateTaskCheckItem(checkItem);

        // Then
        verify(taskCheckItemMapper, times(1)).updateById((TaskCheckItem) any());
    }

    @Test
    void testDeleteTaskCheckItem() {
        // Given
        Task task = new Task();
        task.setId(1L);
        task.setDeleted(false);
        task.setReporterId(1L);
        task.setAssigneeId(1L);

        TaskCheckItem checkItem = new TaskCheckItem();
        checkItem.setId(1L);
        checkItem.setTaskId(1L);

        when(taskCheckItemMapper.selectById(1L)).thenReturn(checkItem);
        when(taskMapper.selectById(1L)).thenReturn(task);

        // When
        taskService.deleteTaskCheckItem(1L, 1L);

        // Then
        verify(taskCheckItemMapper, times(1)).deleteById(1L);
    }

    // ============ B4: 子任务关闭拦截 ============

    /**
     * 辅助：构造一个存在且有权限的任务（reporterId=1L, status=TODO）
     */
    private Task buildAccessibleTask(Long id) {
        Task t = new Task();
        t.setId(id);
        t.setDeleted(false);
        t.setReporterId(1L);
        t.setAssigneeId(1L);
        t.setStatus(0); // TODO
        return t;
    }

    @Test
    void shouldBlockCloseMainTask_whenSubtasksOpen() {
        // Given: 主任务 + 一个未完成子任务（status=IN_PROGRESS=1）
        Task main = buildAccessibleTask(1L);
        Task sub1 = new Task();
        sub1.setId(2L);
        sub1.setStatus(1); // 未完成
        Task sub2 = new Task();
        sub2.setId(3L);
        sub2.setStatus(3); // 已完成

        when(taskMapper.selectById(1L)).thenReturn(main);
        when(taskMapper.selectList(any())).thenReturn(java.util.Arrays.asList(sub1, sub2));

        // When & Then: 关闭主任务(status=3) 应抛 BusinessException
        BusinessException ex = assertThrows(BusinessException.class,
                () -> taskService.updateTaskStatus(1L, 3, 1L));
        assertTrue(ex.getMessage().contains("未完成的子任务"));
        // 不应执行更新
        verify(taskMapper, never()).updateById((Task) any());
    }

    @Test
    void shouldAllowCloseMainTask_whenAllSubtasksDone() {
        // Given: 主任务 + 所有子任务已完成
        Task main = buildAccessibleTask(1L);
        Task sub1 = new Task();
        sub1.setId(2L);
        sub1.setStatus(3); // 已完成

        when(taskMapper.selectById(1L)).thenReturn(main);
        when(taskMapper.selectList(any())).thenReturn(java.util.Arrays.asList(sub1));
        when(taskMapper.updateById((Task) any())).thenReturn(1);

        // When: 正常关闭
        taskService.updateTaskStatus(1L, 3, 1L);

        // Then: 更新被执行
        verify(taskMapper, times(1)).updateById((Task) any());
    }

    // ============ B5: 前置依赖阻塞 ============

    @Test
    void shouldBlockInProgress_whenDependencyIncomplete() {
        // Given: 主任务(TODO) 依赖一个未完成的前置任务
        Task main = buildAccessibleTask(1L);
        Task dep = new Task();
        dep.setId(2L);
        dep.setStatus(1); // 前置依赖未完成

        TaskDependency depRel = new TaskDependency();
        depRel.setPrerequisiteTaskId(2L);
        depRel.setDependentTaskId(1L);

        when(taskMapper.selectById(1L)).thenReturn(main);
        when(taskMapper.selectList(any())).thenReturn(java.util.Collections.emptyList()); // 无子任务
        when(taskDependencyMapper.selectList(any())).thenReturn(java.util.Arrays.asList(depRel));
        when(taskMapper.selectBatchIds(any())).thenReturn(java.util.Collections.singletonList(dep));

        // When & Then: 转 IN_PROGRESS(1) 应被拦截
        BusinessException ex = assertThrows(BusinessException.class,
                () -> taskService.updateTaskStatus(1L, 1, 1L));
        assertTrue(ex.getMessage().contains("未完成的前置依赖任务"));
        verify(taskMapper, never()).updateById((Task) any());
    }

    @Test
    void shouldAllowInProgress_whenAllDependenciesComplete() {
        // Given: 主任务(TODO)，依赖的前置任务全部已完成
        Task main = buildAccessibleTask(1L);
        Task dep = new Task();
        dep.setId(2L);
        dep.setStatus(3); // 前置依赖已完成

        TaskDependency depRel = new TaskDependency();
        depRel.setPrerequisiteTaskId(2L);
        depRel.setDependentTaskId(1L);

        when(taskMapper.selectById(1L)).thenReturn(main);
        when(taskMapper.selectList(any())).thenReturn(java.util.Collections.emptyList()); // 无子任务
        when(taskDependencyMapper.selectList(any())).thenReturn(java.util.Arrays.asList(depRel));
        when(taskMapper.selectBatchIds(any())).thenReturn(java.util.Collections.singletonList(dep));
        when(taskMapper.updateById((Task) any())).thenReturn(1);

        // When: 转 IN_PROGRESS(1) 正常执行
        taskService.updateTaskStatus(1L, 1, 1L);

        // Then
        verify(taskMapper, times(1)).updateById((Task) any());
    }
}
