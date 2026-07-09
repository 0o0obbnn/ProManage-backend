package com.promanage.api.controller;

import com.promanage.api.dto.response.NotificationResponse;
import com.promanage.api.exception.GlobalExceptionHandler;
import com.promanage.api.mapper.NotificationDtoMapper;
import com.promanage.service.INotificationService;
import com.promanage.service.ITaskService;
import com.promanage.service.IUserService;
import com.promanage.service.mapper.UserMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * DTO {@code @Valid} 拒绝测试（PR-4 acceptance）。
 * <p>
 * 验证 {@link com.promanage.api.dto.request.BatchIdRequest} 与
 * {@link com.promanage.api.dto.request.CreateSubTaskRequest} 的校验注解
 * 能正确拒绝非法请求体（空体 / 缺失必填字段）→ HTTP 400。
 * </p>
 * <p>
 * 使用 standalone MockMvc（与 {@code NotificationControllerTest} 等既有测试一致），
 * 绑定 {@link GlobalExceptionHandler} 以把 {@code MethodArgumentNotValidException}
 * 映射为 400。
 * </p>
 */
@ExtendWith(MockitoExtension.class)
class DtoValidationTest {

    private MockMvc mockMvc;

    @Mock
    private ITaskService taskService;

    @Mock
    private IUserService userService;

    @Mock
    private INotificationService notificationService;

    @Mock
    private NotificationDtoMapper notificationDtoMapper;

    @Mock
    private UserMapper userMapper;

    @BeforeEach
    void setUp() {
        SubTaskController subTaskController = new SubTaskController(taskService, userService);
        NotificationController notificationController =
                new NotificationController(notificationService, notificationDtoMapper, userMapper);

        mockMvc = MockMvcBuilders.standaloneSetup(subTaskController, notificationController)
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    @DisplayName("BatchIdRequest: 空请求体应返回 400（缺 ids）")
    void batchIdRequest_emptyBody_shouldReturn400() throws Exception {
        mockMvc.perform(post("/api/v1/notifications/batch-delete")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("CreateSubTaskRequest: 缺 title 应返回 400")
    void createSubTaskRequest_missingTitle_shouldReturn400() throws Exception {
        mockMvc.perform(post("/api/v1/tasks/1/subtasks")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest());
    }
}
