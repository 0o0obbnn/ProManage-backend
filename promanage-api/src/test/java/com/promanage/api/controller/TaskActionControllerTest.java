package com.promanage.api.controller;

import com.promanage.api.exception.GlobalExceptionHandler;
import com.promanage.api.dto.request.CreateTaskRequest;
import com.promanage.api.dto.request.UpdateTaskRequest;
import com.promanage.service.entity.Task;
import com.promanage.service.ITaskService;
import com.promanage.service.IUserService;
import com.promanage.common.result.PageResult;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.Collections;
import java.util.List;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class TaskActionControllerTest {

    @Mock
    private ITaskService taskService;

    @Mock
    private IUserService userService;

    @InjectMocks
    private TaskActionController taskActionController;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(taskActionController)
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();

        UsernamePasswordAuthenticationToken authentication =
                new UsernamePasswordAuthenticationToken(
                        "testUser",
                        null,
                        Collections.singletonList(new SimpleGrantedAuthority("ROLE_USER"))
                );
        authentication.setDetails(java.util.Map.of("userId", 1L));
        SecurityContextHolder.getContext().setAuthentication(authentication);

        // Lenient stubs to prevent NPE during task response conversion
        Mockito.lenient().when(taskService.listTaskComments(anyLong(), anyInt(), anyInt()))
                .thenReturn(PageResult.of(Collections.emptyList(), 0L, 1, 1));
        Mockito.lenient().when(taskService.countTaskAttachments(anyLong()))
                .thenReturn(0);
        Mockito.lenient().when(taskService.listSubtasks(anyLong()))
                .thenReturn(Collections.emptyList());
        Mockito.lenient().when(taskService.listTaskDependencies(anyLong()))
                .thenReturn(Collections.emptyList());
        Mockito.lenient().when(taskService.listTaskActivities(anyLong(), anyInt(), anyInt()))
                .thenReturn(PageResult.of(Collections.emptyList(), 0L, 1, 1));
    }

    @AfterEach
    void clearContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void createTask_shouldReturnCreated() throws Exception {
        Task task = new Task();
        task.setId(20L);
        task.setTitle("Action Task");

        when(taskService.createTask(any(Task.class))).thenReturn(20L);
        when(taskService.getTaskById(eq(20L))).thenReturn(task);

        mockMvc.perform(post("/api/v1/projects/1/tasks")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "title": "Action Task",
                                    "description": "Create a task for action test",
                                    "status": 0,
                                    "priority": 2
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.id").value(20))
                .andExpect(jsonPath("$.data.title").value("Action Task"));
    }

    @Test
    void updateTask_shouldReturnSuccess() throws Exception {
        Task task = new Task();
        task.setId(20L);
        task.setTitle("Updated Action Task");

        when(taskService.getTaskById(eq(20L))).thenReturn(task);
        doNothing().when(taskService).updateTask(any(Task.class));

        mockMvc.perform(put("/api/v1/tasks/20")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "title": "Updated Action Task",
                                    "status": 1
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.id").value(20))
                .andExpect(jsonPath("$.data.title").value("Updated Action Task"));
    }

    @Test
    void deleteTask_shouldReturnSuccess() throws Exception {
        doNothing().when(taskService).deleteTask(eq(20L), eq(1L));

        mockMvc.perform(delete("/api/v1/tasks/20"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200));
    }
}
