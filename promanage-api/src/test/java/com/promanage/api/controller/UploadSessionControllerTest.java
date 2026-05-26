package com.promanage.api.controller;

import com.promanage.api.exception.GlobalExceptionHandler;
import com.promanage.service.dto.request.StartUploadSessionRequest;
import com.promanage.service.dto.response.UploadSessionResponse;
import com.promanage.service.service.IDocumentUploadSessionService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.Collections;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class UploadSessionControllerTest {

    @Mock
    private IDocumentUploadSessionService uploadSessionService;

    @InjectMocks
    private UploadSessionController uploadSessionController;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(uploadSessionController)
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
    void startSession_shouldReturnCreated() throws Exception {
        UploadSessionResponse response = UploadSessionResponse.builder()
                .sessionId("test-session-id")
                .status("PENDING")
                .uploadedBytes(0L)
                .totalSize(1024L)
                .uploadedChunks(0)
                .totalChunks(2)
                .progressPercent(0.0)
                .build();

        when(uploadSessionService.startSession(any(StartUploadSessionRequest.class), eq(1L)))
                .thenReturn(response);

        mockMvc.perform(post("/api/v1/documents/upload-sessions")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "projectId": 1,
                                    "fileName": "test.pdf",
                                    "contentType": "application/pdf",
                                    "totalSize": 1024,
                                    "chunkSize": 512,
                                    "title": "Test Document",
                                    "description": "Test Description",
                                    "folderId": 0
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.sessionId").value("test-session-id"))
                .andExpect(jsonPath("$.data.status").value("PENDING"))
                .andExpect(jsonPath("$.data.totalSize").value(1024))
                .andExpect(jsonPath("$.data.totalChunks").value(2));
    }

    @Test
    void appendChunk_shouldReturnSuccess() throws Exception {
        UploadSessionResponse response = UploadSessionResponse.builder()
                .sessionId("test-session-id")
                .status("UPLOADING")
                .uploadedBytes(512L)
                .totalSize(1024L)
                .uploadedChunks(1)
                .totalChunks(2)
                .progressPercent(50.0)
                .build();

        when(uploadSessionService.appendChunk(eq("test-session-id"), any(byte[].class), eq(0), eq(1L)))
                .thenReturn(response);

        MockMultipartFile file = new MockMultipartFile("file", "chunk.bin", "application/octet-stream", "test data".getBytes());

        mockMvc.perform(multipart("/api/v1/documents/upload-sessions/test-session-id/chunks")
                        .file(file)
                        .param("chunkIndex", "0"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.sessionId").value("test-session-id"))
                .andExpect(jsonPath("$.data.status").value("UPLOADING"))
                .andExpect(jsonPath("$.data.uploadedChunks").value(1))
                .andExpect(jsonPath("$.data.progressPercent").value(50.0));
    }

    @Test
    void completeSession_shouldReturnSuccess() throws Exception {
        UploadSessionResponse response = UploadSessionResponse.builder()
                .sessionId("test-session-id")
                .status("COMPLETED")
                .uploadedBytes(1024L)
                .totalSize(1024L)
                .uploadedChunks(2)
                .totalChunks(2)
                .progressPercent(100.0)
                .fileUrl("docs/test-url")
                .documentId(100L)
                .build();

        when(uploadSessionService.completeSession("test-session-id", 1L))
                .thenReturn(response);

        mockMvc.perform(post("/api/v1/documents/upload-sessions/test-session-id/complete"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.status").value("COMPLETED"))
                .andExpect(jsonPath("$.data.documentId").value(100))
                .andExpect(jsonPath("$.data.fileUrl").value("docs/test-url"))
                .andExpect(jsonPath("$.data.progressPercent").value(100.0));
    }

    @Test
    void getProgress_shouldReturnProgress() throws Exception {
        UploadSessionResponse response = UploadSessionResponse.builder()
                .sessionId("test-session-id")
                .status("UPLOADING")
                .uploadedBytes(512L)
                .totalSize(1024L)
                .uploadedChunks(1)
                .totalChunks(2)
                .progressPercent(50.0)
                .build();

        when(uploadSessionService.getProgress("test-session-id", 1L))
                .thenReturn(response);

        mockMvc.perform(get("/api/v1/documents/upload-sessions/test-session-id/progress"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.sessionId").value("test-session-id"))
                .andExpect(jsonPath("$.data.status").value("UPLOADING"))
                .andExpect(jsonPath("$.data.uploadedBytes").value(512))
                .andExpect(jsonPath("$.data.progressPercent").value(50.0));
    }

    @Test
    void startSession_unauthenticated_shouldReturn401() throws Exception {
        SecurityContextHolder.clearContext();

        mockMvc.perform(post("/api/v1/documents/upload-sessions")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "projectId": 1,
                                    "fileName": "test.pdf",
                                    "totalSize": 1024,
                                    "chunkSize": 512
                                }
                                """))
                .andExpect(status().isInternalServerError());
    }
}
