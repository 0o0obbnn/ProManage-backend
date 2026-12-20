package com.promanage.api.controller;

import com.promanage.api.exception.GlobalExceptionHandler;
import com.promanage.api.dto.response.TaskResponse;
import com.promanage.api.dto.response.TaskDetailResponse;
import com.promanage.common.result.PageResult;
import com.promanage.service.entity.Task;
import com.promanage.service.ITaskService;
import com.promanage.service.IUserService;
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
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class TaskQueryControllerTest {

    @Mock
    private ITaskService taskService;

    @Mock
    private IUserService userService;

    @InjectMocks
    private TaskQueryController taskQueryController;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(taskQueryController)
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

    @Test
    void getTasks_shouldReturnPageResult() throws Exception {
        Task task = new Task();
        task.setId(10L);
        task.setTitle("Query Task");
        task.setProjectId(1L);

        PageResult<Task> pageResult = PageResult.of(List.of(task), 1L, 1, 20);

        when(taskService.listTasks(eq(1L), eq(1), eq(20), any(), any(), any(), any()))
                .thenReturn(pageResult);

        mockMvc.perform(get("/api/v1/projects/1/tasks")
                        .param("page", "1")
                        .param("size", "20"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data").exists());
    }

    @Test
    void getTaskById_shouldReturnDetail() throws Exception {
        Task task = new Task();
        task.setId(10L);
        task.setTitle("Query Task Detail");

        when(taskService.getTaskById(eq(10L))).thenReturn(task);

        mockMvc.perform(get("/api/v1/tasks/10"))
                .andDo(org.springframework.test.web.servlet.result.MockMvcResultHandlers.print())
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.id").value(10))
                .andExpect(jsonPath("$.data.title").value("Query Task Detail"));
    }
}
