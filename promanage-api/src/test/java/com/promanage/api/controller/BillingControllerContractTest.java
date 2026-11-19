package com.promanage.api.controller;

import com.promanage.api.exception.GlobalExceptionHandler;
import com.promanage.infrastructure.security.SecurityUtils;
import com.promanage.service.IBillingService;
import com.promanage.service.dto.response.BillingPlanResponse;
import com.promanage.service.dto.response.OrganizationSubscriptionResponse;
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
import java.util.Optional;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
@DisplayName("BillingController 契约测试")
class BillingControllerContractTest {

    private MockMvc mockMvc;

    @Mock
    private IBillingService billingService;

    @InjectMocks
    private BillingController billingController;

    private MockedStatic<SecurityUtils> securityUtils;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(billingController)
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
        securityUtils = mockStatic(SecurityUtils.class);
        securityUtils.when(SecurityUtils::getCurrentUserId).thenReturn(Optional.of(9L));
    }

    @AfterEach
    void tearDown() {
        securityUtils.close();
    }

    @Test
    @DisplayName("GET /api/v1/billing/plans 返回套餐目录")
    void shouldListPlans() throws Exception {
        when(billingService.listPlans()).thenReturn(List.of(BillingPlanResponse.builder()
                .code("FREE").name("免费版").priceCnyPerMonth(0)
                .maxSeats(5).maxProjects(5).maxDocuments(50).maxTasks(100).storageGb(1)
                .build()));

        mockMvc.perform(get("/api/v1/billing/plans"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].code").value("FREE"))
                .andExpect(jsonPath("$.data[0].maxSeats").value(5));
    }

    @Test
    @DisplayName("GET /organizations/{orgId}/subscription 返回订阅状态")
    void shouldGetSubscription() throws Exception {
        when(billingService.getSubscription(eq(1L), eq(9L))).thenReturn(OrganizationSubscriptionResponse.builder()
                .organizationId(1L).plan("FREE").licensePlanType("FREE").licenseStatus("ACTIVE")
                .usedProjects(2L).usedDocuments(10L).usedTasks(30L)
                .build());

        mockMvc.perform(get("/api/v1/billing/organizations/1/subscription"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.plan").value("FREE"))
                .andExpect(jsonPath("$.data.usedProjects").value(2));
    }

    @Test
    @DisplayName("POST subscription 开通订阅并返回最新状态")
    void shouldSubscribe() throws Exception {
        when(billingService.subscribe(eq(1L), any(), eq(9L))).thenReturn(OrganizationSubscriptionResponse.builder()
                .organizationId(1L).plan("PROFESSIONAL").licensePlanType("PROFESSIONAL")
                .build());

        mockMvc.perform(post("/api/v1/billing/organizations/1/subscription")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"plan\":\"PROFESSIONAL\",\"months\":12}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.plan").value("PROFESSIONAL"));
    }

    @Test
    @DisplayName("POST subscription 非法 plan 返回 400 Problem Details")
    void shouldRejectInvalidPlan() throws Exception {
        mockMvc.perform(post("/api/v1/billing/organizations/1/subscription")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"plan\":\"\"}"))
                .andExpect(status().isBadRequest());
    }
}
