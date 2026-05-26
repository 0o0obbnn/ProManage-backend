package com.promanage.api.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.promanage.api.exception.GlobalExceptionHandler;
import com.promanage.service.ILicenseService;
import com.promanage.service.dto.response.LicenseOverviewResponse;
import com.promanage.service.entity.License;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.time.LocalDateTime;
import java.util.Optional;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import com.promanage.infrastructure.security.SecurityUtils;

@ExtendWith(MockitoExtension.class)
class LicenseControllerContractTest {

    private MockMvc mockMvc;

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Mock
    private ILicenseService licenseService;

    @InjectMocks
    private LicenseController licenseController;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(licenseController)
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    void shouldGetOverview_whenGetLicenseOverview() throws Exception {
        LicenseOverviewResponse overview = LicenseOverviewResponse.builder()
                .organizationId(1L)
                .status("TRIAL")
                .planType("FREE")
                .seatsQuota(5)
                .activeSeats(2)
                .build();
        when(licenseService.getOverview(1L)).thenReturn(overview);

        mockMvc.perform(get("/api/v1/licenses/organizations/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.organizationId").value(1))
                .andExpect(jsonPath("$.data.status").value("TRIAL"));
    }

    @Test
    void shouldActivateLicense_whenPostActivate() throws Exception {
        License license = new License();
        license.setId(1L);
        license.setOrganizationId(1L);
        license.setStatus("ACTIVE");
        license.setPlanType("PRO");
        license.setSeatsQuota(20);
        when(licenseService.activateLicense(eq(1L), any(), eq(99L))).thenReturn(license);

        try (MockedStatic<SecurityUtils> mocked = mockStatic(SecurityUtils.class)) {
            mocked.when(SecurityUtils::getCurrentUserId).thenReturn(Optional.of(99L));

            String body = """
                    {
                      "planType": "PRO",
                      "seatsQuota": 20,
                      "validUntil": "%s"
                    }
                    """.formatted(LocalDateTime.now().plusDays(30));

            mockMvc.perform(post("/api/v1/licenses/organizations/1/activate")
                            .contentType("application/json")
                            .content(body))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value(200))
                    .andExpect(jsonPath("$.data.status").value("ACTIVE"));
        }
    }

    @Test
    void shouldRevokeLicense_whenPostRevoke() throws Exception {
        License license = new License();
        license.setId(2L);
        license.setOrganizationId(1L);
        license.setStatus("REVOKED");
        when(licenseService.revokeLicense(1L, 77L)).thenReturn(license);

        try (MockedStatic<SecurityUtils> mocked = mockStatic(SecurityUtils.class)) {
            mocked.when(SecurityUtils::getCurrentUserId).thenReturn(Optional.of(77L));

            mockMvc.perform(post("/api/v1/licenses/organizations/1/revoke"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value(200))
                    .andExpect(jsonPath("$.data.status").value("REVOKED"));
        }
    }
}
