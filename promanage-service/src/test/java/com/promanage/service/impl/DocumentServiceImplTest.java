package com.promanage.service.impl;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.promanage.common.domain.ResultCode;
import com.promanage.common.exception.BusinessException;
import com.promanage.common.result.PageResult;
import com.promanage.service.IProjectService;
import com.promanage.service.dto.request.AutosaveRequest;
import com.promanage.service.dto.request.DocumentSearchRequest;
import com.promanage.service.dto.request.DocumentUploadRequest;
import com.promanage.service.dto.request.UpdateDocumentRequest;
import com.promanage.service.dto.response.DocumentDownloadInfo;
import com.promanage.service.entity.Document;
import com.promanage.infrastructure.minio.MinioService;
import com.promanage.service.mapper.DocumentMapper;
import com.promanage.service.IDocumentAccessLogService;
import com.promanage.service.IDocumentFavoriteService;
import com.promanage.service.IDocumentFolderService;
import com.promanage.service.IDocumentVersionService;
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
    private IDocumentAccessLogService documentAccessLogService;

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
        // Inject DocumentAccessLogService mock (injected via @Autowired in service)
        ReflectionTestUtils.setField(documentService, "documentAccessLogService", documentAccessLogService);
        // Inject localUploadDir to avoid NullPointerException
        ReflectionTestUtils.setField(documentService, "localUploadDir", "./target/uploads");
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

    // ==========================================
    // File Upload Validation Tests
    // ==========================================

    @Nested
    @ExtendWith(MockitoExtension.class)
    class FileUploadValidation {

        @Test
        void shouldThrowException_whenFileSizeExceedsLimit() {
            // Given - 创建超过500MB的文件
            byte[] largeFileContent = new byte[524288001]; // 500MB + 1 byte
            DocumentUploadRequest request = new DocumentUploadRequest();
            request.setProjectId(1L);
            request.setTitle("大文件");
            request.setFile(new MockMultipartFile("file", "large.pdf", "application/pdf", largeFileContent));

            // 使用 lenient stubbing 因为异常在权限验证之前抛出
            lenient().doNothing().when(documentPermissionService).validateProjectCreateAccess(1L, 99L);

            // When & Then
            BusinessException exception = assertThrows(BusinessException.class, () -> {
                documentService.upload(request, 99L);
            });

            assertEquals(ResultCode.PARAM_ERROR.getCode(), exception.getCode());
            assertTrue(exception.getMessage().contains("文件大小超过限制"));
            assertTrue(exception.getMessage().contains("500"));
        }

        @Test
        void shouldThrowException_whenFileTypeNotAllowed() {
            // Given - 不允许的文件类型 .exe
            DocumentUploadRequest request = new DocumentUploadRequest();
            request.setProjectId(1L);
            request.setTitle("可执行文件");
            request.setFile(new MockMultipartFile("file", "program.exe", "application/octet-stream", "content".getBytes()));

            lenient().doNothing().when(documentPermissionService).validateProjectCreateAccess(1L, 99L);

            // When & Then
            BusinessException exception = assertThrows(BusinessException.class, () -> {
                documentService.upload(request, 99L);
            });

            assertEquals(ResultCode.PARAM_ERROR.getCode(), exception.getCode());
            assertTrue(exception.getMessage().contains("不支持的文件类型"));
            assertTrue(exception.getMessage().contains("exe"));
        }

        @Test
        void shouldThrowException_whenFileHasNoExtension() {
            // Given - 没有扩展名的文件
            DocumentUploadRequest request = new DocumentUploadRequest();
            request.setProjectId(1L);
            request.setTitle("无扩展名文件");
            request.setFile(new MockMultipartFile("file", "filename", "text/plain", "content".getBytes()));

            lenient().doNothing().when(documentPermissionService).validateProjectCreateAccess(1L, 99L);

            // When & Then
            BusinessException exception = assertThrows(BusinessException.class, () -> {
                documentService.upload(request, 99L);
            });

            assertEquals(ResultCode.PARAM_ERROR.getCode(), exception.getCode());
            assertTrue(exception.getMessage().contains("无法识别文件类型"));
        }

        @Test
        void shouldAllowUpload_whenFileTypesAreValid() throws Exception {
            // 测试多个允许的文件类型
            String[] allowedTypes = {"pdf", "doc", "docx", "xls", "xlsx", "txt", "md", "png", "jpg"};

            for (String fileType : allowedTypes) {
                DocumentUploadRequest request = new DocumentUploadRequest();
                request.setProjectId(1L);
                request.setTitle("测试文件." + fileType);
                request.setFile(new MockMultipartFile("file",
                    "test." + fileType,
                    "application/octet-stream",
                    "small content".getBytes()));

                doNothing().when(documentPermissionService).validateProjectCreateAccess(1L, 99L);
                when(documentMapper.insert(any(Document.class))).thenAnswer(invocation -> {
                    Document doc = invocation.getArgument(0);
                    doc.setId(1L);
                    return 1;
                });

                // Should not throw
                Document result = documentService.upload(request, 99L);
                assertNotNull(result);

                // Reset mocks for next iteration
                reset(documentPermissionService, documentMapper);
            }
        }

        @Test
        void shouldSupportCaseInsensitiveExtensions() throws Exception {
            // Given - 大写扩展名应该也能通过
            DocumentUploadRequest request = new DocumentUploadRequest();
            request.setProjectId(1L);
            request.setTitle("PDF文件");
            request.setFile(new MockMultipartFile("file", "document.PDF", "application/pdf", "content".getBytes()));

            doNothing().when(documentPermissionService).validateProjectCreateAccess(1L, 99L);
            when(documentMapper.insert(any(Document.class))).thenAnswer(invocation -> {
                Document doc = invocation.getArgument(0);
                doc.setId(1L);
                return 1;
            });

            // Should not throw - 大写扩展名应该被接受
            Document result = documentService.upload(request, 99L);
            assertNotNull(result);
        }

        @Test
        void shouldSanitizeStoragePath_whenOriginalNameContainsPathTraversal() throws Exception {
            // #2 回归: 原始文件名带路径遍历成分时，存储名必须剥离路径并落在上传目录内
            DocumentUploadRequest request = new DocumentUploadRequest();
            request.setProjectId(1L);
            request.setTitle("穿越文件名");
            request.setFile(new MockMultipartFile("file", "../../etc/passwd.pdf",
                    "application/pdf", "content".getBytes()));

            doNothing().when(documentPermissionService).validateProjectCreateAccess(1L, 99L);
            when(documentMapper.insert(any(Document.class))).thenAnswer(invocation -> {
                Document doc = invocation.getArgument(0);
                doc.setId(1L);
                return 1;
            });

            Document result = documentService.upload(request, 99L);
            assertNotNull(result);

            String fileUrl = result.getFileUrl();
            assertNotNull(fileUrl);
            assertFalse(fileUrl.contains(".."), "fileUrl 不应包含路径遍历成分: " + fileUrl);

            String storedName = fileUrl.substring(fileUrl.lastIndexOf('/') + 1);
            var uploadRoot = java.nio.file.Paths.get("./target/uploads").normalize().toAbsolutePath();
            var stored = uploadRoot.resolve(storedName).normalize();
            assertTrue(stored.toAbsolutePath().startsWith(uploadRoot),
                    "文件必须落在上传目录内: " + stored);
            assertTrue(stored.toFile().exists(), "存储文件应真实写入: " + stored);
        }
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

    // ==========================================
    // Autosave Tests
    // ==========================================

    @Nested
    class AutosaveDocument {

        private Long documentId = 10L;
        private Long userId = 1L;

        @Test
        void shouldUpdateTitleAndContent_whenContentChanged() {
            // Given
            Document existingDoc = new Document();
            existingDoc.setId(documentId);
            existingDoc.setTitle("Original Title");
            existingDoc.setContent("Original content");

            AutosaveRequest request = new AutosaveRequest();
            request.setTitle("Autosaved Title");
            request.setContent("Autosaved content");

            when(documentMapper.selectById(documentId)).thenReturn(existingDoc);
            doNothing().when(documentPermissionService).validateDocumentUpdateAccess(documentId, userId);
            when(documentMapper.updateById(any(Document.class))).thenReturn(1);

            // When
            Document result = documentService.autosave(documentId, request, userId);

            // Then
            assertNotNull(result);
            verify(documentMapper).updateById(argThat((Document doc) ->
                    doc.getId().equals(documentId)
                    && "Autosaved Title".equals(doc.getTitle())
                    && "Autosaved content".equals(doc.getContent())
            ));
            // Must NOT create a version
            verify(documentVersionService, never()).autoCreateVersion(anyLong(), anyString(), anyLong());
            // Must record EDIT access
            verify(documentAccessLogService).recordAccess(userId, documentId, "EDIT");
        }

        @Test
        void shouldSkipUpdate_whenNothingChanged() {
            // Given
            Document existingDoc = new Document();
            existingDoc.setId(documentId);
            existingDoc.setTitle("Same Title");
            existingDoc.setContent("Same content");

            AutosaveRequest request = new AutosaveRequest();
            request.setTitle("Same Title");
            request.setContent("Same content");

            when(documentMapper.selectById(documentId)).thenReturn(existingDoc);
            doNothing().when(documentPermissionService).validateDocumentUpdateAccess(documentId, userId);

            // When
            Document result = documentService.autosave(documentId, request, userId);

            // Then
            assertNotNull(result);
            assertSame(existingDoc, result);
            verify(documentMapper, never()).updateById(any(Document.class));
            verify(documentVersionService, never()).autoCreateVersion(anyLong(), anyString(), anyLong());
            verify(documentAccessLogService, never()).recordAccess(anyLong(), anyLong(), anyString());
        }

        @Test
        void shouldUpdateTitleOnly_whenOnlyTitleChanged() {
            // Given
            Document existingDoc = new Document();
            existingDoc.setId(documentId);
            existingDoc.setTitle("Old Title");
            existingDoc.setContent("Same content");

            AutosaveRequest request = new AutosaveRequest();
            request.setTitle("New Title");
            request.setContent("Same content");

            when(documentMapper.selectById(documentId)).thenReturn(existingDoc);
            doNothing().when(documentPermissionService).validateDocumentUpdateAccess(documentId, userId);
            when(documentMapper.updateById(any(Document.class))).thenReturn(1);

            // When
            Document result = documentService.autosave(documentId, request, userId);

            // Then
            assertNotNull(result);
            verify(documentMapper).updateById(any(Document.class));
            verify(documentAccessLogService).recordAccess(userId, documentId, "EDIT");
        }

        @Test
        void shouldUpdateContentOnly_whenOnlyContentChanged() {
            // Given
            Document existingDoc = new Document();
            existingDoc.setId(documentId);
            existingDoc.setTitle("Same Title");
            existingDoc.setContent("Old content");

            AutosaveRequest request = new AutosaveRequest();
            request.setTitle("Same Title");
            request.setContent("New content");

            when(documentMapper.selectById(documentId)).thenReturn(existingDoc);
            doNothing().when(documentPermissionService).validateDocumentUpdateAccess(documentId, userId);
            when(documentMapper.updateById(any(Document.class))).thenReturn(1);

            // When
            Document result = documentService.autosave(documentId, request, userId);

            // Then
            assertNotNull(result);
            verify(documentMapper).updateById(any(Document.class));
            verify(documentAccessLogService).recordAccess(userId, documentId, "EDIT");
        }

        @Test
        void shouldSkipUpdate_whenBothFieldsAreNull() {
            // Given
            Document existingDoc = new Document();
            existingDoc.setId(documentId);
            existingDoc.setTitle("Title");
            existingDoc.setContent("Content");

            AutosaveRequest request = new AutosaveRequest();
            // Both fields are null

            when(documentMapper.selectById(documentId)).thenReturn(existingDoc);
            doNothing().when(documentPermissionService).validateDocumentUpdateAccess(documentId, userId);

            // When
            Document result = documentService.autosave(documentId, request, userId);

            // Then - null fields mean "no change requested"
            assertNotNull(result);
            assertSame(existingDoc, result);
            verify(documentMapper, never()).updateById(any(Document.class));
        }

        @Test
        void shouldThrowException_whenUserHasNoEditPermission() {
            // Given
            doThrow(new BusinessException(ResultCode.FORBIDDEN, "无权更新此文档"))
                    .when(documentPermissionService).validateDocumentUpdateAccess(documentId, userId);

            AutosaveRequest request = new AutosaveRequest();
            request.setTitle("New Title");
            request.setContent("New content");

            // When & Then
            BusinessException exception = assertThrows(
                    BusinessException.class,
                    () -> documentService.autosave(documentId, request, userId)
            );

            assertTrue(exception.getMessage().contains("无权更新"));
            verify(documentMapper, never()).updateById(any(Document.class));
        }

        @Test
        void shouldThrowException_whenDocumentNotFound() {
            // Given
            when(documentMapper.selectById(documentId)).thenReturn(null);
            doNothing().when(documentPermissionService).validateDocumentUpdateAccess(documentId, userId);

            AutosaveRequest request = new AutosaveRequest();
            request.setTitle("New Title");
            request.setContent("New content");

            // When & Then
            assertThrows(
                    BusinessException.class,
                    () -> documentService.autosave(documentId, request, userId)
            );

            verify(documentMapper, never()).updateById(any(Document.class));
        }

        @Test
        void shouldNeverCreateVersion_evenWhenContentChanges() {
            // Given
            Document existingDoc = new Document();
            existingDoc.setId(documentId);
            existingDoc.setTitle("Title");
            existingDoc.setContent("Old content");

            AutosaveRequest request = new AutosaveRequest();
            request.setContent("New content");

            when(documentMapper.selectById(documentId)).thenReturn(existingDoc);
            doNothing().when(documentPermissionService).validateDocumentUpdateAccess(documentId, userId);
            when(documentMapper.updateById(any(Document.class))).thenReturn(1);

            // When
            documentService.autosave(documentId, request, userId);

            // Then - key differentiator from updateDocument: no version created
            verify(documentVersionService, never()).autoCreateVersion(anyLong(), anyString(), anyLong());
        }
    }
}
