package com.promanage.api.controller;

import com.promanage.api.exception.GlobalExceptionHandler;
import com.promanage.service.entity.SecurityPolicy;
import com.promanage.service.ISecurityPolicyService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.time.LocalDateTime;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class PolicyControllerTest {

    private MockMvc mockMvc;

    @Mock
    private ISecurityPolicyService securityPolicyService;

    @InjectMocks
    private PolicyController policyController;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(policyController)
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    @DisplayName("should get policies list")
    void shouldGetPoliciesList() throws Exception {
        SecurityPolicy policy = new SecurityPolicy();
        policy.setId(1L);
        policy.setName("Test Policy");
        policy.setScope("GLOBAL");
        policy.setRiskLevel("LOW");
        policy.setEnabled(true);
        policy.setUpdateTime(LocalDateTime.of(2026, 5, 28, 12, 0));

        when(securityPolicyService.listPolicies()).thenReturn(List.of(policy));

        mockMvc.perform(get("/api/v1/admin/policies"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data[0].id").value(1))
                .andExpect(jsonPath("$.data[0].name").value("Test Policy"))
                .andExpect(jsonPath("$.data[0].scope").value("GLOBAL"))
                .andExpect(jsonPath("$.data[0].riskLevel").value("LOW"))
                .andExpect(jsonPath("$.data[0].enabled").value(true));
    }

    @Test
    @DisplayName("should create policy")
    void shouldCreatePolicy() throws Exception {
        SecurityPolicy policy = new SecurityPolicy();
        policy.setId(1L);
        policy.setName("New Policy");
        policy.setScope("GLOBAL");
        policy.setRiskLevel("MEDIUM");
        policy.setEnabled(true);

        when(securityPolicyService.createPolicy(any(SecurityPolicy.class))).thenReturn(policy);

        mockMvc.perform(post("/api/v1/admin/policies")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"New Policy\",\"scope\":\"GLOBAL\",\"riskLevel\":\"MEDIUM\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.id").value(1))
                .andExpect(jsonPath("$.data.name").value("New Policy"))
                .andExpect(jsonPath("$.data.scope").value("GLOBAL"))
                .andExpect(jsonPath("$.data.riskLevel").value("MEDIUM"))
                .andExpect(jsonPath("$.data.enabled").value(true));
    }

    @Test
    @DisplayName("should update policy")
    void shouldUpdatePolicy() throws Exception {
        SecurityPolicy policy = new SecurityPolicy();
        policy.setId(2L);
        policy.setName("Updated Policy");
        policy.setScope("USER_SESSION");
        policy.setRiskLevel("HIGH");
        policy.setEnabled(true);

        when(securityPolicyService.updatePolicy(any(SecurityPolicy.class))).thenReturn(policy);

        mockMvc.perform(put("/api/v1/admin/policies/2")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Updated Policy\",\"scope\":\"USER_SESSION\",\"riskLevel\":\"HIGH\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.id").value(2))
                .andExpect(jsonPath("$.data.name").value("Updated Policy"))
                .andExpect(jsonPath("$.data.scope").value("USER_SESSION"))
                .andExpect(jsonPath("$.data.riskLevel").value("HIGH"));
    }

    @Test
    @DisplayName("should update policy status")
    void shouldUpdatePolicyStatus() throws Exception {
        when(securityPolicyService.updateStatus(eq(3L), eq(false))).thenReturn(true);

        mockMvc.perform(put("/api/v1/admin/policies/3/status")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"enabled\":false}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.success").value(true));
    }
}
