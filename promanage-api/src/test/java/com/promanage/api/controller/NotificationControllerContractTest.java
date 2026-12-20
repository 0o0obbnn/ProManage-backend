package com.promanage.api.controller;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.promanage.api.exception.GlobalExceptionHandler;
import com.promanage.api.mapper.NotificationDtoMapper;
import com.promanage.service.INotificationService;
import com.promanage.service.entity.Notification;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Collections;

import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class NotificationControllerContractTest {

    private MockMvc mockMvc;

    @Mock
    private INotificationService notificationService;

    @Mock
    private NotificationDtoMapper notificationDtoMapper;

    @InjectMocks
    private NotificationController notificationController;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(notificationController)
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
    }

    @AfterEach
    void clearContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void shouldListNotifications_whenGetNotifications() throws Exception {
        Page<Notification> page = new Page<>(1, 10, 1);
        page.setRecords(List.of(new Notification()));

        when(notificationService.getUserNotifications(eq(1L), eq(1), eq(10))).thenReturn(page);
        when(notificationDtoMapper.toDtoList(page.getRecords())).thenReturn(List.of());

        mockMvc.perform(get("/api/v1/notifications"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200));
    }

    @Test
    void shouldMarkAllRead_whenPostNotificationsMarkAllRead() throws Exception {
        when(notificationService.markAllAsRead(eq(1L))).thenReturn(true);

        mockMvc.perform(post("/api/v1/notifications/mark-all-read"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data").value(true));
    }

    @Test
    void shouldDispatchDigest_whenPostNotificationsDigestDispatch() throws Exception {
        when(notificationService.dispatchDigestNotificationsNow()).thenReturn(2);

        mockMvc.perform(post("/api/v1/notifications/digest/dispatch"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data").value(2));
    }

    @Test
    void shouldGetPendingDigestCount_whenGetNotificationsDigestPendingCount() throws Exception {
        when(notificationService.getPendingDigestCount(eq(1L))).thenReturn(5L);

        mockMvc.perform(get("/api/v1/notifications/digest/pending-count"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data").value(5));
    }
}
