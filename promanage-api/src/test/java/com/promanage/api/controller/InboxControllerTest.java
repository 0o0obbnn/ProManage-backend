package com.promanage.api.controller;

import com.promanage.api.exception.GlobalExceptionHandler;
import com.promanage.common.result.PageResult;
import com.promanage.infrastructure.security.SecurityUtils;
import com.promanage.service.IInboxService;
import com.promanage.service.IPermissionService;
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

import java.util.List;
import java.util.Map;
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
class InboxControllerTest {

    private MockMvc mockMvc;

    @Mock
    private IInboxService inboxService;

    @Mock
    private IPermissionService permissionService;

    @InjectMocks
    private InboxController inboxController;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(inboxController)
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    @DisplayName("should list inbox items")
    void shouldListInboxItems() throws Exception {
        PageResult<Map<String, Object>> pageResult = PageResult.of(
                List.of(Map.of("id", 1L, "type", "TASK")),
                1L,
                1,
                20
        );

        try (MockedStatic<SecurityUtils> securityUtils = mockStatic(SecurityUtils.class)) {
            securityUtils.when(SecurityUtils::getCurrentUserId).thenReturn(Optional.of(1L));
            when(inboxService.listInboxItems(eq(1L), eq(1), eq(20), any(), any(), any(), any()))
                    .thenReturn(pageResult);

            mockMvc.perform(get("/api/v1/inbox/items"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value(200))
                    .andExpect(jsonPath("$.data.list[0].id").value(1));
        }
    }

    @Test
    @DisplayName("should batch mark inbox items read")
    void shouldBatchMarkRead() throws Exception {
        try (MockedStatic<SecurityUtils> securityUtils = mockStatic(SecurityUtils.class)) {
            securityUtils.when(SecurityUtils::getCurrentUserId).thenReturn(Optional.of(1L));
            when(inboxService.batchMarkRead(eq(1L), any())).thenReturn(new IInboxService.BatchActionResult(true, 2));

            mockMvc.perform(post("/api/v1/inbox/items/read")
                            .contentType("application/json")
                            .content("{\"itemIds\":[1,2]}"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value(200))
                    .andExpect(jsonPath("$.data.success").value(true))
                    .andExpect(jsonPath("$.data.affectedCount").value(2));
        }
    }

    @Test
    @DisplayName("should approve inbox approval item")
    void shouldApproveInboxApprovalItem() throws Exception {
        try (MockedStatic<SecurityUtils> securityUtils = mockStatic(SecurityUtils.class)) {
            securityUtils.when(SecurityUtils::getCurrentUserId).thenReturn(Optional.of(1L));
            when(permissionService.canApproveChangeRequest(eq(1L), eq(12L))).thenReturn(true);
            when(inboxService.approve(eq(1L), eq(12L), any())).thenReturn(true);

            mockMvc.perform(post("/api/v1/inbox/approvals/12/approve")
                            .contentType("application/json")
                            .content("{\"comment\":\"ok\"}"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value(200))
                    .andExpect(jsonPath("$.data.success").value(true));
        }
    }
}
