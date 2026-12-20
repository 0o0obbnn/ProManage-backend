package com.promanage.api.controller;

import com.promanage.api.exception.GlobalExceptionHandler;
import com.promanage.infrastructure.security.SecurityUtils;
import com.promanage.service.IWebhookService;
import com.promanage.service.dto.request.CreateWebhookRequest;
import com.promanage.service.entity.Webhook;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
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
@DisplayName("WebhookController 契约测试")
class WebhookControllerContractTest {

    private MockMvc mockMvc;

    @Mock
    private IWebhookService webhookService;

    @InjectMocks
    private WebhookController webhookController;

    private MockedStatic<SecurityUtils> securityUtils;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(webhookController)
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
        securityUtils = mockStatic(SecurityUtils.class);
        securityUtils.when(SecurityUtils::getCurrentOrganizationId).thenReturn(java.util.Optional.of(1L));
        securityUtils.when(SecurityUtils::getCurrentUserId).thenReturn(java.util.Optional.of(9L));
    }

    @AfterEach
    void tearDown() {
        securityUtils.close();
    }

    private Webhook webhook() {
        final Webhook w = new Webhook();
        w.setId(5L);
        w.setOrganizationId(1L);
        w.setName("CI 通知");
        w.setUrl("https://example.com/hook");
        w.setEvents("*");
        w.setStatus(Webhook.STATUS_ENABLED);
        return w;
    }

    @Test
    @DisplayName("GET /api/v1/open-platform/webhooks 返回组织 Webhook 列表")
    void shouldListWebhooks() throws Exception {
        when(webhookService.listByOrganization(1L)).thenReturn(List.of(webhook()));

        mockMvc.perform(get("/api/v1/open-platform/webhooks"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].id").value(5))
                .andExpect(jsonPath("$.data[0].name").value("CI 通知"));
    }

    @Test
    @DisplayName("POST 创建 Webhook，https 校验通过时返回实体")
    void shouldCreateWebhook() throws Exception {
        when(webhookService.create(eq(1L), eq(9L), any(CreateWebhookRequest.class))).thenReturn(webhook());

        mockMvc.perform(post("/api/v1/open-platform/webhooks")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"CI 通知\",\"url\":\"https://example.com/hook\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.id").value(5));
    }

    @Test
    @DisplayName("POST 非法 url（非 https）返回 400 Problem Details")
    void shouldRejectInsecureUrl() throws Exception {
        mockMvc.perform(post("/api/v1/open-platform/webhooks")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"CI 通知\",\"url\":\"http://example.com/hook\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("PUT 更新 Webhook")
    void shouldUpdateWebhook() throws Exception {
        when(webhookService.update(eq(1L), eq(5L), eq(9L), any())).thenReturn(webhook());

        mockMvc.perform(put("/api/v1/open-platform/webhooks/5")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"DISABLED\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.id").value(5));
    }

    @Test
    @DisplayName("DELETE 删除 Webhook 返回成功")
    void shouldDeleteWebhook() throws Exception {
        mockMvc.perform(delete("/api/v1/open-platform/webhooks/5"))
                .andExpect(status().isOk());
    }
}
