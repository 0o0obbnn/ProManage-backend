package com.promanage.service.impl;

import com.promanage.common.config.UploadProperties;
import com.promanage.common.domain.ResultCode;
import com.promanage.common.exception.BusinessException;
import com.promanage.service.dto.request.StartUploadSessionRequest;
import com.promanage.service.dto.response.UploadSessionResponse;
import com.promanage.service.entity.DocumentUploadSession;
import com.promanage.service.infrastructure.minio.MinioService;
import com.promanage.service.mapper.DocumentUploadSessionMapper;
import com.promanage.service.service.IDocumentService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class DocumentUploadSessionServiceImplTest {

    @Mock
    private DocumentUploadSessionMapper sessionMapper;

    @Mock
    private IDocumentService documentService;

    @Mock
    private UploadProperties uploadProperties;

    @Mock
    private MinioService minioService;

    @InjectMocks
    private DocumentUploadSessionServiceImpl uploadSessionService;

    @TempDir
    Path tempDir;

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(uploadSessionService, "tempDir", tempDir.toString());
        ReflectionTestUtils.setField(uploadSessionService, "minioEnabled", false);
    }

    @Test
    void startSession_success() {
        StartUploadSessionRequest request = new StartUploadSessionRequest();
        request.setProjectId(1L);
        request.setFileName("test.pdf");
        request.setContentType("application/pdf");
        request.setTotalSize(1024L);
        request.setChunkSize(512L);
        request.setTitle("Test Document");
        request.setDescription("Test Description");
        request.setFolderId(0L);

        when(sessionMapper.insert(any(DocumentUploadSession.class))).thenReturn(1);

        UploadSessionResponse response = uploadSessionService.startSession(request, 1L);

        assertNotNull(response);
        assertNotNull(response.getSessionId());
        assertEquals("PENDING", response.getStatus());
        assertEquals(1024L, response.getTotalSize());
        assertEquals(2, response.getTotalChunks());
        assertEquals(0L, response.getUploadedBytes());
        assertEquals(0, response.getUploadedChunks());
        assertEquals(0.0, response.getProgressPercent());

        verify(sessionMapper).insert(any(DocumentUploadSession.class));
    }

    @Test
    void startSession_unauthorized() {
        StartUploadSessionRequest request = new StartUploadSessionRequest();
        request.setProjectId(1L);
        request.setFileName("test.pdf");
        request.setTotalSize(1024L);
        request.setChunkSize(512L);

        BusinessException exception = assertThrows(BusinessException.class,
                () -> uploadSessionService.startSession(request, null));
        assertEquals(ResultCode.UNAUTHORIZED.getCode(), exception.getCode());
    }

    @Test
    void startSession_invalidFileName() {
        StartUploadSessionRequest request = new StartUploadSessionRequest();
        request.setProjectId(1L);
        request.setFileName("");
        request.setTotalSize(1024L);
        request.setChunkSize(512L);

        BusinessException exception = assertThrows(BusinessException.class,
                () -> uploadSessionService.startSession(request, 1L));
        assertEquals(ResultCode.PARAM_ERROR.getCode(), exception.getCode());
    }

    @Test
    void startSession_unsupportedFileType() {
        StartUploadSessionRequest request = new StartUploadSessionRequest();
        request.setProjectId(1L);
        request.setFileName("test.exe");
        request.setTotalSize(1024L);
        request.setChunkSize(512L);

        BusinessException exception = assertThrows(BusinessException.class,
                () -> uploadSessionService.startSession(request, 1L));
        assertEquals(ResultCode.PARAM_ERROR.getCode(), exception.getCode());
    }

    @Test
    void appendChunk_success() throws IOException {
        String sessionId = "test-session-id";
        DocumentUploadSession session = createSession(sessionId, "UPLOADING");
        session.setTempStoragePath(tempDir.resolve(sessionId).toString());

        when(sessionMapper.findBySessionId(sessionId)).thenReturn(session);
        when(sessionMapper.updateById(any(DocumentUploadSession.class))).thenReturn(1);

        byte[] chunkData = "test chunk data".getBytes();
        UploadSessionResponse response = uploadSessionService.appendChunk(sessionId, chunkData, 0, 1L);

        assertNotNull(response);
        assertEquals(sessionId, response.getSessionId());
        assertEquals("UPLOADING", response.getStatus());
        assertEquals(chunkData.length, response.getUploadedBytes());
        assertEquals(1, response.getUploadedChunks());

        verify(sessionMapper).findBySessionId(sessionId);
        verify(sessionMapper).updateById(any(DocumentUploadSession.class));
    }

    @Test
    void appendChunk_sessionNotFound() {
        String sessionId = "non-existent";
        when(sessionMapper.findBySessionId(sessionId)).thenReturn(null);

        BusinessException exception = assertThrows(BusinessException.class,
                () -> uploadSessionService.appendChunk(sessionId, "test".getBytes(), 0, 1L));
        assertEquals(ResultCode.NOT_FOUND.getCode(), exception.getCode());
    }

    @Test
    void appendChunk_unauthorizedUploader() {
        String sessionId = "test-session-id";
        DocumentUploadSession session = createSession(sessionId, "UPLOADING");
        session.setUploaderId(2L);

        when(sessionMapper.findBySessionId(sessionId)).thenReturn(session);

        BusinessException exception = assertThrows(BusinessException.class,
                () -> uploadSessionService.appendChunk(sessionId, "test".getBytes(), 0, 1L));
        assertEquals(ResultCode.FORBIDDEN.getCode(), exception.getCode());
    }

    @Test
    void appendChunk_invalidChunkIndex() {
        String sessionId = "test-session-id";
        DocumentUploadSession session = createSession(sessionId, "UPLOADING");
        session.setTotalChunks(2);

        when(sessionMapper.findBySessionId(sessionId)).thenReturn(session);

        BusinessException exception = assertThrows(BusinessException.class,
                () -> uploadSessionService.appendChunk(sessionId, "test".getBytes(), 5, 1L));
        assertEquals(ResultCode.PARAM_ERROR.getCode(), exception.getCode());
    }

    @Test
    void appendChunk_completedSession() {
        String sessionId = "test-session-id";
        DocumentUploadSession session = createSession(sessionId, "COMPLETED");

        when(sessionMapper.findBySessionId(sessionId)).thenReturn(session);

        BusinessException exception = assertThrows(BusinessException.class,
                () -> uploadSessionService.appendChunk(sessionId, "test".getBytes(), 0, 1L));
        assertEquals(ResultCode.INVALID_STATUS.getCode(), exception.getCode());
    }

    @Test
    void completeSession_success() throws IOException {
        String sessionId = "test-session-id";
        DocumentUploadSession session = createSession(sessionId, "UPLOADING");
        session.setTempStoragePath(tempDir.resolve(sessionId).toString());
        session.setUploadedChunks(2);
        session.setUploadedBytes(30L);

        // Create chunk files
        Files.createDirectories(tempDir.resolve(sessionId));
        Files.write(tempDir.resolve(sessionId).resolve("chunk_0"), "Hello ".getBytes());
        Files.write(tempDir.resolve(sessionId).resolve("chunk_1"), "World!".getBytes());

        when(sessionMapper.findBySessionId(sessionId)).thenReturn(session);
        when(sessionMapper.updateById(any(DocumentUploadSession.class))).thenReturn(1);
        when(documentService.create(any())).thenReturn(100L);

        UploadSessionResponse response = uploadSessionService.completeSession(sessionId, 1L);

        assertNotNull(response);
        assertEquals(sessionId, response.getSessionId());
        assertEquals("COMPLETED", response.getStatus());
        assertEquals(100L, response.getDocumentId());
        assertEquals(100.0, response.getProgressPercent());

        verify(sessionMapper, times(1)).findBySessionId(sessionId);
        verify(sessionMapper, atLeastOnce()).updateById(any(DocumentUploadSession.class));
        verify(documentService).create(any());
    }

    @Test
    void completeSession_alreadyCompleted() {
        String sessionId = "test-session-id";
        DocumentUploadSession session = createSession(sessionId, "COMPLETED");
        session.setDocumentId(100L);
        session.setFileUrl("docs/test-url");

        when(sessionMapper.findBySessionId(sessionId)).thenReturn(session);

        UploadSessionResponse response = uploadSessionService.completeSession(sessionId, 1L);

        assertNotNull(response);
        assertEquals("COMPLETED", response.getStatus());
        assertEquals(100L, response.getDocumentId());
        assertEquals("docs/test-url", response.getFileUrl());
    }

    @Test
    void completeSession_sessionNotFound() {
        String sessionId = "non-existent";
        when(sessionMapper.findBySessionId(sessionId)).thenReturn(null);

        BusinessException exception = assertThrows(BusinessException.class,
                () -> uploadSessionService.completeSession(sessionId, 1L));
        assertEquals(ResultCode.NOT_FOUND.getCode(), exception.getCode());
    }

    @Test
    void completeSession_emptyChunks() {
        String sessionId = "test-session-id";
        DocumentUploadSession session = createSession(sessionId, "UPLOADING");
        session.setTempStoragePath(tempDir.resolve(sessionId).toString());
        session.setUploadedChunks(0);

        when(sessionMapper.findBySessionId(sessionId)).thenReturn(session);

        BusinessException exception = assertThrows(BusinessException.class,
                () -> uploadSessionService.completeSession(sessionId, 1L));
        assertEquals(ResultCode.FILE_UPLOAD_FAILED.getCode(), exception.getCode());
    }

    @Test
    void getProgress_success() {
        String sessionId = "test-session-id";
        DocumentUploadSession session = createSession(sessionId, "UPLOADING");
        session.setUploadedBytes(512L);
        session.setUploadedChunks(1);

        when(sessionMapper.findBySessionId(sessionId)).thenReturn(session);

        UploadSessionResponse response = uploadSessionService.getProgress(sessionId, 1L);

        assertNotNull(response);
        assertEquals(sessionId, response.getSessionId());
        assertEquals("UPLOADING", response.getStatus());
        assertEquals(512L, response.getUploadedBytes());
        assertEquals(1, response.getUploadedChunks());
        assertEquals(50.0, response.getProgressPercent());
    }

    @Test
    void getProgress_sessionNotFound() {
        String sessionId = "non-existent";
        when(sessionMapper.findBySessionId(sessionId)).thenReturn(null);

        BusinessException exception = assertThrows(BusinessException.class,
                () -> uploadSessionService.getProgress(sessionId, 1L));
        assertEquals(ResultCode.NOT_FOUND.getCode(), exception.getCode());
    }

    @Test
    void getProgress_unauthorized() {
        String sessionId = "test-session-id";
        DocumentUploadSession session = createSession(sessionId, "UPLOADING");
        session.setUploaderId(2L);

        when(sessionMapper.findBySessionId(sessionId)).thenReturn(session);

        BusinessException exception = assertThrows(BusinessException.class,
                () -> uploadSessionService.getProgress(sessionId, 1L));
        assertEquals(ResultCode.FORBIDDEN.getCode(), exception.getCode());
    }

    private DocumentUploadSession createSession(String sessionId, String status) {
        DocumentUploadSession session = new DocumentUploadSession();
        session.setSessionId(sessionId);
        session.setProjectId(1L);
        session.setUploaderId(1L);
        session.setFileName("test.pdf");
        session.setContentType("application/pdf");
        session.setTotalSize(1024L);
        session.setChunkSize(512L);
        session.setUploadedBytes(0L);
        session.setTotalChunks(2);
        session.setUploadedChunks(0);
        session.setStatus(status);
        session.setTempStoragePath(tempDir.resolve(sessionId).toString());
        session.setFolderId(0L);
        session.setTitle("Test Document");
        return session;
    }
}
