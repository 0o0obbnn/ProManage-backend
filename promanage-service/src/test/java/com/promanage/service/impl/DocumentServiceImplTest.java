package com.promanage.service.impl;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.promanage.common.exception.BusinessException;
import com.promanage.common.result.PageResult;
import com.promanage.service.IProjectService;
import com.promanage.service.dto.request.DocumentSearchRequest;
import com.promanage.service.dto.request.DocumentUploadRequest;
import com.promanage.service.dto.request.UpdateDocumentRequest;
import com.promanage.service.dto.response.DocumentDownloadInfo;
import com.promanage.service.entity.Document;
import com.promanage.service.infrastructure.minio.MinioService;
import com.promanage.service.mapper.DocumentMapper;
import com.promanage.service.service.IDocumentFavoriteService;
import com.promanage.service.service.IDocumentFolderService;
import com.promanage.service.service.IDocumentVersionService;
import jakarta.servlet.http.HttpServletResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDateTime;
import java.util.Collections;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class DocumentServiceImplTest {

    @Mock
    private DocumentMapper documentMapper;
    
    @Mock
    private IDocumentFolderService documentFolderService;
    
    @Mock
    private IProjectService projectService;
    
    @Mock
    private DocumentSearchService documentSearchService;
    
    @Mock
    private DocumentPermissionService documentPermissionService;
    
    @Mock
    private DocumentTagManagementService documentTagManagementService;
    
    @Mock
    private DocumentStatisticsService documentStatisticsService;

    @Mock
    private IDocumentFavoriteService documentFavoriteService;

    @Mock
    private IDocumentVersionService documentVersionService;

    @Mock
    private MinioService minioService;

    @Mock
    private HttpServletResponse response;

    @InjectMocks
    private DocumentServiceImpl documentService;

    @BeforeEach
    void setUp() {
        // MinIO disabled by default; MinIO nested tests enable it in their own @BeforeEach
        ReflectionTestUtils.setField(documentService, "minioEnabled", false);
        // Inject MinioService mock (non-final field, not injected by @InjectMocks constructor)
        ReflectionTestUtils.setField(documentService, "minioService", minioService);
        // Inject DocumentVersionService mock (injected via @Autowired in service)
        ReflectionTestUtils.setField(documentService, "documentVersionService", documentVersionService);
    }

    @Test
    void searchDocuments_withAllParameters_shouldReturnFilteredResults() {
        // Given
        DocumentSearchRequest request = new DocumentSearchRequest();
        request.setPage(1);
        request.setPageSize(20);
        request.setProjectId(1L);

        PageResult<Document> expectedResult = PageResult.of(Collections.emptyList(), 0L, 1, 20);

        when(documentSearchService.searchDocuments(any())).thenReturn(expectedResult);

        // When
        PageResult<Document> result = documentService.searchDocuments(request, 1L);

        // Then
        assertNotNull(result);
        assertEquals(0, result.getTotal());
        verify(documentSearchService, times(1)).searchDocuments(any());
    }

    @Test
    void searchDocuments_withMinimalParameters_shouldReturnResults() {
        // Given
        DocumentSearchRequest request = new DocumentSearchRequest();
        request.setPage(1);
        request.setPageSize(20);

        PageResult<Document> expectedResult = PageResult.of(Collections.emptyList(), 0L, 1, 20);

        when(documentSearchService.searchDocuments(any())).thenReturn(expectedResult);

        // When
        PageResult<Document> result = documentService.searchDocuments(request, 1L);

        // Then
        assertNotNull(result);
        assertEquals(0, result.getTotal());
        verify(documentSearchService, times(1)).searchDocuments(any());
    }

    @Test
    void shouldToggleFavorite_whenCallingToggleFavorite() {
        doNothing().when(documentFavoriteService).toggleFavorite(10L, 1L, true);

        documentService.toggleFavorite(10L, 1L, true);

        verify(documentFavoriteService).toggleFavorite(10L, 1L, true);
    }

    @Test
    void shouldReturnTrue_whenDocumentIsFavorited() {
        when(documentFavoriteService.isFavorited(10L, 1L)).thenReturn(true);

        boolean favorited = documentService.isFavorited(10L, 1L);

        assertTrue(favorited);
        verify(documentFavoriteService).isFavorited(10L, 1L);
    }

    @Test
    void shouldReturnFalse_whenDocumentNotFavorited() {
        when(documentFavoriteService.isFavorited(10L, 1L)).thenReturn(false);

        boolean favorited = documentService.isFavorited(10L, 1L);

        assertFalse(favorited);
        verify(documentFavoriteService).isFavorited(10L, 1L);
    }

    @Test
    void shouldReturnCount_whenGetFavoriteCount() {
        when(documentFavoriteService.getFavoriteCount(10L)).thenReturn(7);

        int count = documentService.getFavoriteCount(10L, 1L);

        assertEquals(7, count);
        verify(documentFavoriteService).getFavoriteCount(10L);
    }

    @Test
    void shouldUploadDocument_whenValidFile() throws Exception {
        DocumentUploadRequest request = new DocumentUploadRequest();
        request.setProjectId(1L);
        request.setTitle("设计说明");
        request.setDescription("desc");
        request.setFile(new MockMultipartFile("file", "design.md", "text/markdown", "hello".getBytes()));

        doNothing().when(documentPermissionService).validateProjectCreateAccess(1L, 99L);

        Document document = documentService.upload(request, 99L);

        assertNotNull(document);
        assertEquals("设计说明", document.getTitle());
        assertEquals(5L, document.getFileSize());
        assertNotNull(document.getFileUrl());
        verify(documentMapper).insert(any(Document.class));
    }

    @Test
    void shouldReturnDownloadInfo_whenDocumentExists() {
        Document document = new Document();
        document.setId(10L);
        document.setTitle("API文档");
        document.setFileUrl("https://example.com/file.pdf");
        document.setFileSize(1024L);
        document.setContentType("application/pdf");
        when(documentMapper.selectById(10L)).thenReturn(document);
        doNothing().when(documentPermissionService).validateDocumentAccess(10L, 1L);

        DocumentDownloadInfo info = documentService.getDownloadInfo(10L, 1L);

        assertEquals("https://example.com/file.pdf", info.getFileUrl());
        assertEquals("API文档", info.getFileName());
        assertEquals(1024L, info.getFileSize());
        assertEquals("application/pdf", info.getContentType());
    }

    @Test
    void shouldRedirectWhenDownloadDocumentCalled() throws Exception {
        Document document = new Document();
        document.setId(10L);
        document.setTitle("API文档");
        document.setFileUrl("https://example.com/file.pdf");
        when(documentMapper.selectById(10L)).thenReturn(document);
        doNothing().when(documentPermissionService).validateDocumentAccess(10L, 1L);

        documentService.downloadDocument(10L, 1L, response);

        verify(response).sendRedirect("https://example.com/file.pdf");
    }

    // ==========================================
    // MinIO Integration Tests
    // ==========================================

    @Nested
    class MinioUploadIntegration {

        @BeforeEach
        void enableMinio() {
            ReflectionTestUtils.setField(documentService, "minioEnabled", true);
        }

        @Test
        void shouldCallMinioUpload_whenMinioEnabled_andUploadDocument() throws Exception {
            // Given
            DocumentUploadRequest request = new DocumentUploadRequest();
            request.setProjectId(1L);
            request.setTitle("设计说明书");
            request.setDescription("版本V2");
            request.setFile(new MockMultipartFile("file", "design.pdf", "application/pdf", "pdf-content".getBytes()));

            doNothing().when(documentPermissionService).validateProjectCreateAccess(1L, 99L);
            when(minioService.upload(any(), anyLong(), eq("application/pdf")))
                    .thenReturn("docs/uuid-design");

            // When
            Document result = documentService.upload(request, 99L);

            // Then
            assertNotNull(result);
            assertEquals("docs/uuid-design", result.getFileUrl());
            assertEquals("设计说明书", result.getTitle());
            verify(minioService).upload(any(), eq(11L), eq("application/pdf"));
            verify(documentMapper).insert(any(Document.class));
        }

        @Test
        void shouldFallbackToPlaceholder_whenMinioUploadFails() throws Exception {
            // Given
            DocumentUploadRequest request = new DocumentUploadRequest();
            request.setProjectId(1L);
            request.setTitle("Backup doc");
            request.setFile(new MockMultipartFile("file", "backup.txt", "text/plain", "data".getBytes()));

            doNothing().when(documentPermissionService).validateProjectCreateAccess(1L, 99L);
            when(minioService.upload(any(), anyLong(), anyString()))
                    .thenThrow(new RuntimeException("MinIO unavailable"));

            // When
            Document result = documentService.upload(request, 99L);

            // Then
            assertNotNull(result);
            assertNotNull(result.getFileUrl());
            // Should fall back to placeholder URL when MinIO fails
            assertTrue(result.getFileUrl().startsWith("/api/v1/documents/files/"));
            verify(documentMapper).insert(any(Document.class));
        }

        @Test
        void shouldUsePlaceholder_whenMinioDisabled() throws Exception {
            // Given - explicitly disable MinIO (overrides nested @BeforeEach)
            ReflectionTestUtils.setField(documentService, "minioEnabled", false);

            DocumentUploadRequest request = new DocumentUploadRequest();
            request.setProjectId(1L);
            request.setTitle("Local doc");
            request.setFile(new MockMultipartFile("file", "local.md", "text/markdown", "hello".getBytes()));

            doNothing().when(documentPermissionService).validateProjectCreateAccess(1L, 99L);

            // When
            Document result = documentService.upload(request, 99L);

            // Then
            assertNotNull(result);
            assertTrue(result.getFileUrl().startsWith("/api/v1/documents/files/"));
            // MinioService should NOT be called
            verify(minioService, never()).upload(any(), anyLong(), anyString());
            verify(documentMapper).insert(any(Document.class));
        }
    }

    @Nested
    class MinioDownloadIntegration {

        @BeforeEach
        void enableMinio() {
            ReflectionTestUtils.setField(documentService, "minioEnabled", true);
        }

        @Test
        void shouldReturnPresignedUrl_whenMinioEnabled_andGetDownloadInfo() {
            // Given
            Document document = new Document();
            document.setId(10L);
            document.setTitle("报告.pdf");
            document.setFileUrl("docs/abc-123-report.pdf");
            document.setFileSize(2048L);
            document.setContentType("application/pdf");
            when(documentMapper.selectById(10L)).thenReturn(document);
            doNothing().when(documentPermissionService).validateDocumentAccess(10L, 1L);
            when(minioService.generatePresignedGetUrl("docs/abc-123-report.pdf"))
                    .thenReturn("http://minio:9000/promanage/docs/abc-123-report.pdf?X-Amz-Signature=...");

            // When
            DocumentDownloadInfo info = documentService.getDownloadInfo(10L, 1L);

            // Then
            assertEquals("http://minio:9000/promanage/docs/abc-123-report.pdf?X-Amz-Signature=...", info.getFileUrl());
            assertEquals("报告.pdf", info.getFileName());
            assertEquals(2048L, info.getFileSize());
            verify(minioService).generatePresignedGetUrl("docs/abc-123-report.pdf");
        }

        @Test
        void shouldReturnDirectUrl_whenMinioDisabled_andGetDownloadInfo() {
            // Given
            ReflectionTestUtils.setField(documentService, "minioEnabled", false);

            Document document = new Document();
            document.setId(11L);
            document.setTitle("Legacy doc");
            document.setFileUrl("/api/v1/documents/files/123-legacy.pdf");
            document.setFileSize(1024L);
            document.setContentType("application/pdf");
            when(documentMapper.selectById(11L)).thenReturn(document);
            doNothing().when(documentPermissionService).validateDocumentAccess(11L, 1L);

            // When
            DocumentDownloadInfo info = documentService.getDownloadInfo(11L, 1L);

            // Then
            assertEquals("/api/v1/documents/files/123-legacy.pdf", info.getFileUrl());
            // MinioService should NOT be called
            verify(minioService, never()).generatePresignedGetUrl(anyString());
        }

        @Test
        void shouldReturnStoredUrl_whenMinioPresignFails() {
            // Given
            Document document = new Document();
            document.setId(12L);
            document.setTitle("Resilient doc");
            document.setFileUrl("docs/xyz-resilient.pdf");
            document.setFileSize(512L);
            document.setContentType("application/pdf");
            when(documentMapper.selectById(12L)).thenReturn(document);
            doNothing().when(documentPermissionService).validateDocumentAccess(12L, 1L);
            when(minioService.generatePresignedGetUrl("docs/xyz-resilient.pdf"))
                    .thenThrow(new RuntimeException("MinIO connection refused"));

            // When
            DocumentDownloadInfo info = documentService.getDownloadInfo(12L, 1L);

            // Then - falls back to stored object key
            assertNotNull(info);
            assertEquals("docs/xyz-resilient.pdf", info.getFileUrl());
            assertEquals("Resilient doc", info.getFileName());
        }
    }

    // ==========================================
    // Changelog Validation Tests
    // ==========================================

    @Nested
    class UpdateDocumentChangelogValidation {

        private Long documentId = 10L;
        private Long updaterId = 1L;

        @Test
        void shouldThrowException_whenContentChanged_andChangelogIsNull() {
            // Given
            Document existingDoc = new Document();
            existingDoc.setId(documentId);
            existingDoc.setTitle("Original Title");
            existingDoc.setContent("Original content");

            UpdateDocumentRequest request = new UpdateDocumentRequest();
            request.setTitle("Updated Title");
            request.setContent("Updated content");
            request.setChangelog(null); // Missing changelog

            when(documentMapper.selectById(documentId)).thenReturn(existingDoc);
            doNothing().when(documentPermissionService).validateDocumentUpdateAccess(documentId, updaterId);

            // When & Then
            BusinessException exception = assertThrows(
                BusinessException.class,
                () -> documentService.updateDocument(documentId, request, updaterId)
            );

            assertTrue(exception.getMessage().contains("必须提供变更说明"));
            assertEquals(400, exception.getCode());

            // Verify that version creation was NOT called
            verify(documentVersionService, never()).autoCreateVersion(anyLong(), anyString(), anyLong());
        }

        @Test
        void shouldThrowException_whenContentChanged_andChangelogIsEmpty() {
            // Given
            Document existingDoc = new Document();
            existingDoc.setId(documentId);
            existingDoc.setTitle("Original Title");
            existingDoc.setContent("Original content");

            UpdateDocumentRequest request = new UpdateDocumentRequest();
            request.setTitle("Updated Title");
            request.setContent("Updated content");
            request.setChangelog(""); // Empty changelog

            when(documentMapper.selectById(documentId)).thenReturn(existingDoc);
            doNothing().when(documentPermissionService).validateDocumentUpdateAccess(documentId, updaterId);

            // When & Then
            BusinessException exception = assertThrows(
                BusinessException.class,
                () -> documentService.updateDocument(documentId, request, updaterId)
            );

            assertTrue(exception.getMessage().contains("必须提供变更说明"));
            assertEquals(400, exception.getCode());

            // Verify that version creation was NOT called
            verify(documentVersionService, never()).autoCreateVersion(anyLong(), anyString(), anyLong());
        }

        @Test
        void shouldThrowException_whenContentChanged_andChangelogIsBlank() {
            // Given
            Document existingDoc = new Document();
            existingDoc.setId(documentId);
            existingDoc.setTitle("Original Title");
            existingDoc.setContent("Original content");

            UpdateDocumentRequest request = new UpdateDocumentRequest();
            request.setTitle("Updated Title");
            request.setContent("Updated content");
            request.setChangelog("   "); // Blank changelog (only spaces)

            when(documentMapper.selectById(documentId)).thenReturn(existingDoc);
            doNothing().when(documentPermissionService).validateDocumentUpdateAccess(documentId, updaterId);

            // When & Then
            BusinessException exception = assertThrows(
                BusinessException.class,
                () -> documentService.updateDocument(documentId, request, updaterId)
            );

            assertTrue(exception.getMessage().contains("必须提供变更说明"));
            assertEquals(400, exception.getCode());

            // Verify that version creation was NOT called
            verify(documentVersionService, never()).autoCreateVersion(anyLong(), anyString(), anyLong());
        }

        @Test
        void shouldSucceed_whenContentChanged_andChangelogIsProvided() {
            // Given
            Document existingDoc = new Document();
            existingDoc.setId(documentId);
            existingDoc.setTitle("Original Title");
            existingDoc.setContent("Original content");

            UpdateDocumentRequest request = new UpdateDocumentRequest();
            request.setTitle("Updated Title");
            request.setContent("Updated content");
            request.setChangelog("Updated feature requirements");

            when(documentMapper.selectById(documentId)).thenReturn(existingDoc);
            doNothing().when(documentPermissionService).validateDocumentUpdateAccess(documentId, updaterId);
            when(documentMapper.updateById(any(Document.class))).thenReturn(1);
            when(documentVersionService.autoCreateVersion(documentId, "Updated feature requirements", updaterId))
                .thenReturn("1.1.0");

            // When
            Document result = documentService.updateDocument(documentId, request, updaterId);

            // Then
            assertNotNull(result);
            verify(documentMapper).updateById(any(Document.class));
            verify(documentVersionService).autoCreateVersion(documentId, "Updated feature requirements", updaterId);
        }

        @Test
        void shouldSucceed_whenContentNotChanged_andChangelogIsNull() {
            // Given - Only updating title, not content
            Document existingDoc = new Document();
            existingDoc.setId(documentId);
            existingDoc.setTitle("Original Title");
            existingDoc.setContent("Original content");

            UpdateDocumentRequest request = new UpdateDocumentRequest();
            request.setTitle("Updated Title");
            request.setContent(null); // No content change
            request.setChangelog(null); // No changelog needed

            when(documentMapper.selectById(documentId)).thenReturn(existingDoc);
            doNothing().when(documentPermissionService).validateDocumentUpdateAccess(documentId, updaterId);
            when(documentMapper.updateById(any(Document.class))).thenReturn(1);

            // When
            Document result = documentService.updateDocument(documentId, request, updaterId);

            // Then
            assertNotNull(result);
            verify(documentMapper).updateById(any(Document.class));
            // Verify that version creation was NOT called (no content change)
            verify(documentVersionService, never()).autoCreateVersion(anyLong(), anyString(), anyLong());
        }

        @Test
        void shouldSucceed_whenContentNotChanged_andChangelogIsProvided() {
            // Given - Only updating title, but changelog is provided (should be allowed but not used)
            Document existingDoc = new Document();
            existingDoc.setId(documentId);
            existingDoc.setTitle("Original Title");
            existingDoc.setContent("Original content");

            UpdateDocumentRequest request = new UpdateDocumentRequest();
            request.setTitle("Updated Title");
            request.setContent(null); // No content change
            request.setChangelog("Fixed typo in title");

            when(documentMapper.selectById(documentId)).thenReturn(existingDoc);
            doNothing().when(documentPermissionService).validateDocumentUpdateAccess(documentId, updaterId);
            when(documentMapper.updateById(any(Document.class))).thenReturn(1);

            // When
            Document result = documentService.updateDocument(documentId, request, updaterId);

            // Then
            assertNotNull(result);
            verify(documentMapper).updateById(any(Document.class));
            // Verify that version creation was NOT called (no content change)
            verify(documentVersionService, never()).autoCreateVersion(anyLong(), anyString(), anyLong());
        }

        @Test
        void shouldSucceed_whenContentSameAsExisting_andChangelogIsProvided() {
            // Given - Content is the same (no actual change)
            Document existingDoc = new Document();
            existingDoc.setId(documentId);
            existingDoc.setTitle("Original Title");
            existingDoc.setContent("Same content");

            UpdateDocumentRequest request = new UpdateDocumentRequest();
            request.setTitle("Updated Title");
            request.setContent("Same content"); // Same as existing
            request.setChangelog("Updated title only");

            when(documentMapper.selectById(documentId)).thenReturn(existingDoc);
            doNothing().when(documentPermissionService).validateDocumentUpdateAccess(documentId, updaterId);
            when(documentMapper.updateById(any(Document.class))).thenReturn(1);

            // When
            Document result = documentService.updateDocument(documentId, request, updaterId);

            // Then
            assertNotNull(result);
            verify(documentMapper).updateById(any(Document.class));
            // Verify that version creation was NOT called (content is the same)
            verify(documentVersionService, never()).autoCreateVersion(anyLong(), anyString(), anyLong());
        }
    }
}
