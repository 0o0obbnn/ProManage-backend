package com.promanage.api.controller;

import com.promanage.api.dto.response.NotificationResponse;
import com.promanage.api.exception.GlobalExceptionHandler;
import com.promanage.api.mapper.NotificationDtoMapper;
import com.promanage.common.entity.User;
import com.promanage.infrastructure.security.SecurityUtils;
import com.promanage.service.INotificationService;
import com.promanage.service.IUserService;
import com.promanage.service.entity.Notification;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.Optional;

import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class NotificationControllerTest {

    private MockMvc mockMvc;

    @Mock
    private INotificationService notificationService;

    @Mock
    private NotificationDtoMapper notificationDtoMapper;

    @Mock
    private IUserService userService;

    @InjectMocks
    private NotificationController notificationController;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(notificationController)
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    @DisplayName("should get notification detail")
    void shouldGetNotificationDetail() throws Exception {
        Notification notification = new Notification();
        notification.setId(10L);
        NotificationResponse dto = NotificationResponse.builder().id(10L).title("t").build();

        try (MockedStatic<SecurityUtils> securityUtils = mockStatic(SecurityUtils.class)) {
            securityUtils.when(SecurityUtils::getCurrentUserId).thenReturn(Optional.of(1L));
            when(notificationService.getNotificationById(10L, 1L)).thenReturn(notification);
            when(notificationDtoMapper.toDto(notification)).thenReturn(dto);

            mockMvc.perform(get("/api/v1/notifications/10"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value(200))
                    .andExpect(jsonPath("$.data.id").value(10));
        }
    }

    @Test
    @DisplayName("should mark notification read")
    void shouldMarkNotificationRead() throws Exception {
        try (MockedStatic<SecurityUtils> securityUtils = mockStatic(SecurityUtils.class)) {
            securityUtils.when(SecurityUtils::getCurrentUserId).thenReturn(Optional.of(1L));
            when(notificationService.markAsRead(10L, 1L)).thenReturn(true);

            mockMvc.perform(post("/api/v1/notifications/10/read"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value(200))
                    .andExpect(jsonPath("$.data").value(true));
        }
    }

    @Test
    @DisplayName("should batch delete notifications")
    void shouldBatchDeleteNotifications() throws Exception {
        try (MockedStatic<SecurityUtils> securityUtils = mockStatic(SecurityUtils.class)) {
            securityUtils.when(SecurityUtils::getCurrentUserId).thenReturn(Optional.of(1L));
            when(notificationService.deleteNotificationBatch(anyList(), eq(1L))).thenReturn(true);

            mockMvc.perform(post("/api/v1/notifications/batch-delete")
                            .contentType("application/json")
                            .content("{\"ids\":[1,2,3]}"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value(200))
                    .andExpect(jsonPath("$.data.success").value(true))
                    .andExpect(jsonPath("$.data.affectedCount").value(3));
        }
    }

    @Test
    @DisplayName("should clear read notifications")
    void shouldClearReadNotifications() throws Exception {
        try (MockedStatic<SecurityUtils> securityUtils = mockStatic(SecurityUtils.class)) {
            securityUtils.when(SecurityUtils::getCurrentUserId).thenReturn(Optional.of(1L));
            when(notificationService.clearReadNotifications(1L)).thenReturn(2);

            mockMvc.perform(delete("/api/v1/notifications/clear-read"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value(200))
                    .andExpect(jsonPath("$.data.success").value(true))
                    .andExpect(jsonPath("$.data.affectedCount").value(2));
        }
    }

    @Test
    @DisplayName("should return default notification settings")
    void shouldReturnDefaultNotificationSettings() throws Exception {
        try (MockedStatic<SecurityUtils> securityUtils = mockStatic(SecurityUtils.class)) {
            securityUtils.when(SecurityUtils::getCurrentUserId).thenReturn(Optional.of(1L));
            when(userService.getById(1L)).thenReturn(new User());

            mockMvc.perform(get("/api/v1/notifications/settings"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value(200))
                    .andExpect(jsonPath("$.data.emailEnabled").value(true))
                    .andExpect(jsonPath("$.data.types.SYSTEM").value(true));
        }
    }

    @Test
    @DisplayName("should return 5xx ProblemDetail when service throws (R1: 不吞异常交 handler)")
    void shouldReturnProblemDetailWhenServiceThrows() throws Exception {
        try (MockedStatic<SecurityUtils> securityUtils = mockStatic(SecurityUtils.class)) {
            securityUtils.when(SecurityUtils::getCurrentUserId).thenReturn(Optional.of(1L));
            when(notificationService.markAsRead(10L, 1L)).thenThrow(new RuntimeException("boom"));

            mockMvc.perform(post("/api/v1/notifications/10/read"))
                    .andExpect(status().is5xxServerError())
                    .andExpect(jsonPath("$.title").exists());
        }
    }
}
