package com.promanage.api.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.promanage.api.exception.GlobalExceptionHandler;
import com.promanage.infrastructure.security.SecurityUtils;
import com.promanage.service.dto.request.HeartbeatEditSessionRequest;
import com.promanage.service.dto.request.StartEditSessionRequest;
import com.promanage.service.dto.response.EditSessionResponse;
import com.promanage.service.service.IDocumentEditSessionService;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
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

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@ExtendWith(MockitoExtension.class)
class DocumentEditSessionControllerTest {

    private MockMvc mockMvc;

    @Mock
    private IDocumentEditSessionService editSessionService;

    @InjectMocks
    private DocumentEditSessionController editSessionController;

    private final ObjectMapper objectMapper = new ObjectMapper();

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(editSessionController)
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    @DisplayName("POST /documents/{id}/edit-sessions returns 201")
    void startEditSession_returns201() throws Exception {
        when(editSessionService.startSession(anyLong(), any(), anyLong()))
                .thenReturn(EditSessionResponse.builder()
                        .sessionId("sess-123")
                        .documentId(1L)
                        .editorId(1L)
                        .status("ACTIVE")
                        .baseVersion(1L)
                        .hasConflict(false)
                        .build());

        StartEditSessionRequest request = new StartEditSessionRequest();
        request.setProjectId(1L);

        try (MockedStatic<SecurityUtils> mocked = mockStatic(SecurityUtils.class)) {
            mocked.when(SecurityUtils::getCurrentUserId).thenReturn(Optional.of(1L));

            mockMvc.perform(post("/api/v1/documents/1/edit-sessions")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(request)))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.data.sessionId").value("sess-123"))
                    .andExpect(jsonPath("$.data.status").value("ACTIVE"));
        }
    }

    @Test
    @DisplayName("PUT /documents/{id}/edit-sessions/{sid}/heartbeat returns 200")
    void heartbeatEditSession_returns200() throws Exception {
        when(editSessionService.heartbeat(anyString(), any(), anyLong()))
                .thenReturn(EditSessionResponse.builder()
                        .sessionId("sess-123")
                        .documentId(1L)
                        .hasConflict(false)
                        .currentVersion(2L)
                        .build());

        HeartbeatEditSessionRequest request = new HeartbeatEditSessionRequest();
        request.setClientVersion(1L);

        try (MockedStatic<SecurityUtils> mocked = mockStatic(SecurityUtils.class)) {
            mocked.when(SecurityUtils::getCurrentUserId).thenReturn(Optional.of(1L));

            mockMvc.perform(put("/api/v1/documents/1/edit-sessions/sess-123/heartbeat")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(request)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.data.hasConflict").value(false));
        }
    }

    @Test
    @DisplayName("GET /documents/{id}/edit-sessions returns active sessions")
    void listEditSessions_returnsSessions() throws Exception {
        when(editSessionService.listActiveSessions(anyLong(), anyLong()))
                .thenReturn(List.of(
                        EditSessionResponse.builder()
                                .sessionId("sess-123")
                                .editorId(2L)
                                .status("ACTIVE")
                                .lastHeartbeatAt(LocalDateTime.now())
                                .build()
                ));

        try (MockedStatic<SecurityUtils> mocked = mockStatic(SecurityUtils.class)) {
            mocked.when(SecurityUtils::getCurrentUserId).thenReturn(Optional.of(1L));

            mockMvc.perform(get("/api/v1/documents/1/edit-sessions"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.data[0].sessionId").value("sess-123"));
        }
    }

    @Test
    @DisplayName("DELETE /documents/{id}/edit-sessions/{sid} returns 200")
    void closeEditSession_returns200() throws Exception {
        when(editSessionService.closeSession(anyString(), anyLong()))
                .thenReturn(EditSessionResponse.builder()
                        .sessionId("sess-123")
                        .status("CLOSED")
                        .endedAt(LocalDateTime.now())
                        .build());

        try (MockedStatic<SecurityUtils> mocked = mockStatic(SecurityUtils.class)) {
            mocked.when(SecurityUtils::getCurrentUserId).thenReturn(Optional.of(1L));

            mockMvc.perform(delete("/api/v1/documents/1/edit-sessions/sess-123"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.data.status").value("CLOSED"));
        }
    }
}
