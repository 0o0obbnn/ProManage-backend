package com.promanage.service.impl;

import com.promanage.common.exception.BusinessException;
import com.promanage.service.dto.VersionDiffResult;
import com.promanage.service.entity.Document;
import com.promanage.service.entity.DocumentVersion;
import com.promanage.service.mapper.DocumentMapper;
import com.promanage.service.mapper.DocumentVersionMapper;
import com.promanage.service.IPermissionService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("DocumentVersionServiceImpl 单元测试")
class DocumentVersionServiceImplTest {

    @Mock
    private DocumentVersionMapper documentVersionMapper;

    @Mock
    private DocumentMapper documentMapper;

    @Mock
    private IPermissionService permissionService;

    @InjectMocks
    private DocumentVersionServiceImpl documentVersionService;

    private Document testDocument;
    private DocumentVersion testVersion;
    private static final Long DOCUMENT_ID = 1L;
    private static final Long PROJECT_ID = 10L;
    private static final Long USER_ID = 100L;

    @BeforeEach
    void setUp() {
        testDocument = new Document();
        testDocument.setId(DOCUMENT_ID);
        testDocument.setProjectId(PROJECT_ID);
        testDocument.setCreatorId(USER_ID);

        testVersion = new DocumentVersion();
        testVersion.setId(1L);
        testVersion.setDocumentId(DOCUMENT_ID);
        testVersion.setVersionNumber(String.valueOf(1));
        testVersion.setContent("测试文档内容");
        testVersion.setCreatorId(USER_ID);
        testVersion.setChangeLog("初始版本");
    }

    @Test
    @DisplayName("should list versions for document")
    void shouldListVersions_whenDocumentIdProvided() {
        when(documentMapper.selectById(DOCUMENT_ID)).thenReturn(testDocument);
        when(permissionService.isProjectMember(USER_ID, PROJECT_ID)).thenReturn(true);
        when(documentVersionMapper.findByDocumentId(DOCUMENT_ID))
            .thenReturn(Arrays.asList(testVersion));

        List<DocumentVersion> result = documentVersionService.listVersions(DOCUMENT_ID, USER_ID);

        assertThat(result).hasSize(1);
        assertThat(result.get(0).getDocumentId()).isEqualTo(DOCUMENT_ID);
        verify(documentVersionMapper).findByDocumentId(DOCUMENT_ID);
    }

    @Test
    @DisplayName("should return empty list when no versions exist")
    void shouldReturnEmptyList_whenNoVersionsExist() {
        when(documentMapper.selectById(DOCUMENT_ID)).thenReturn(testDocument);
        when(permissionService.isProjectMember(USER_ID, PROJECT_ID)).thenReturn(true);
        when(documentVersionMapper.findByDocumentId(DOCUMENT_ID))
            .thenReturn(Collections.emptyList());

        List<DocumentVersion> result = documentVersionService.listVersions(DOCUMENT_ID, USER_ID);

        assertThat(result).isEmpty();
    }

    // --- compareVersions tests ---

    private void setupPermissionMocks() {
        when(documentMapper.selectById(DOCUMENT_ID)).thenReturn(testDocument);
        when(permissionService.isProjectMember(USER_ID, PROJECT_ID)).thenReturn(true);
    }

    private DocumentVersion makeVersion(Long id, String version, String content, String contentType) {
        DocumentVersion v = new DocumentVersion();
        v.setId(id);
        v.setDocumentId(DOCUMENT_ID);
        v.setVersionNumber(version);
        v.setContent(content);
        v.setContentType(contentType);
        v.setCreatorId(USER_ID);
        v.setTitle("Title " + version);
        v.setFileSize(content != null ? (long) content.length() : 0L);
        v.setContentHash("hash" + version);
        return v;
    }

    @Nested
    @DisplayName("compareVersions 版本差异比较")
    class CompareVersionsTests {

        @Test
        @DisplayName("should throw when documentId is null")
        void shouldThrow_whenDocumentIdNull() {
            assertThatThrownBy(() -> documentVersionService.compareVersions(null, "1.0", "1.1", USER_ID))
                    .isInstanceOf(BusinessException.class)
                    .hasMessageContaining("文档ID和版本号不能为空");
        }

        @Test
        @DisplayName("should throw when fromVersion is blank")
        void shouldThrow_whenFromVersionBlank() {
            assertThatThrownBy(() -> documentVersionService.compareVersions(DOCUMENT_ID, "", "1.1", USER_ID))
                    .isInstanceOf(BusinessException.class)
                    .hasMessageContaining("文档ID和版本号不能为空");
        }

        @Test
        @DisplayName("should throw when toVersion is blank")
        void shouldThrow_whenToVersionBlank() {
            assertThatThrownBy(() -> documentVersionService.compareVersions(DOCUMENT_ID, "1.0", "  ", USER_ID))
                    .isInstanceOf(BusinessException.class)
                    .hasMessageContaining("文档ID和版本号不能为空");
        }

        @Test
        @DisplayName("should throw when from version does not exist")
        void shouldThrow_whenFromVersionNotFound() {
            setupPermissionMocks();
            when(documentVersionMapper.findByDocumentIdAndVersion(DOCUMENT_ID, "1.0")).thenReturn(null);

            assertThatThrownBy(() -> documentVersionService.compareVersions(DOCUMENT_ID, "1.0", "1.1", USER_ID))
                    .isInstanceOf(BusinessException.class)
                    .hasMessageContaining("源版本不存在");
        }

        @Test
        @DisplayName("should throw when to version does not exist")
        void shouldThrow_whenToVersionNotFound() {
            setupPermissionMocks();
            DocumentVersion from = makeVersion(1L, "1.0", "content", "markdown");
            when(documentVersionMapper.findByDocumentIdAndVersion(DOCUMENT_ID, "1.0")).thenReturn(from);
            when(documentVersionMapper.findByDocumentIdAndVersion(DOCUMENT_ID, "1.1")).thenReturn(null);

            assertThatThrownBy(() -> documentVersionService.compareVersions(DOCUMENT_ID, "1.0", "1.1", USER_ID))
                    .isInstanceOf(BusinessException.class)
                    .hasMessageContaining("目标版本不存在");
        }

        @Test
        @DisplayName("should detect added lines in text diff")
        void shouldDetectAddedLines() {
            setupPermissionMocks();
            DocumentVersion from = makeVersion(1L, "1.0", "line1\nline2", "markdown");
            DocumentVersion to = makeVersion(2L, "1.1", "line1\nline2\nline3", "markdown");
            when(documentVersionMapper.findByDocumentIdAndVersion(DOCUMENT_ID, "1.0")).thenReturn(from);
            when(documentVersionMapper.findByDocumentIdAndVersion(DOCUMENT_ID, "1.1")).thenReturn(to);

            VersionDiffResult result = documentVersionService.compareVersions(DOCUMENT_ID, "1.0", "1.1", USER_ID);

            assertThat(result.isTextContent()).isTrue();
            assertThat(result.getFromVersion()).isEqualTo("1.0");
            assertThat(result.getToVersion()).isEqualTo("1.1");
            assertThat(result.getSummary().getAddedLines()).isEqualTo(1);
            assertThat(result.getSummary().getRemovedLines()).isEqualTo(0);
            assertThat(result.getChanges()).anyMatch(c -> "ADDED".equals(c.getType()) && c.getContent().equals("line3"));
        }

        @Test
        @DisplayName("should detect removed lines in text diff")
        void shouldDetectRemovedLines() {
            setupPermissionMocks();
            DocumentVersion from = makeVersion(1L, "1.0", "line1\nline2\nline3", "markdown");
            DocumentVersion to = makeVersion(2L, "1.1", "line1\nline3", "markdown");
            when(documentVersionMapper.findByDocumentIdAndVersion(DOCUMENT_ID, "1.0")).thenReturn(from);
            when(documentVersionMapper.findByDocumentIdAndVersion(DOCUMENT_ID, "1.1")).thenReturn(to);

            VersionDiffResult result = documentVersionService.compareVersions(DOCUMENT_ID, "1.0", "1.1", USER_ID);

            assertThat(result.getSummary().getRemovedLines()).isEqualTo(1);
            assertThat(result.getChanges()).anyMatch(c -> "REMOVED".equals(c.getType()) && c.getContent().equals("line2"));
        }

        @Test
        @DisplayName("should return no changes for identical content")
        void shouldReturnNoChanges_forIdenticalContent() {
            setupPermissionMocks();
            DocumentVersion from = makeVersion(1L, "1.0", "same\ncontent", "markdown");
            DocumentVersion to = makeVersion(2L, "1.1", "same\ncontent", "markdown");
            when(documentVersionMapper.findByDocumentIdAndVersion(DOCUMENT_ID, "1.0")).thenReturn(from);
            when(documentVersionMapper.findByDocumentIdAndVersion(DOCUMENT_ID, "1.1")).thenReturn(to);

            VersionDiffResult result = documentVersionService.compareVersions(DOCUMENT_ID, "1.0", "1.1", USER_ID);

            assertThat(result.getChanges()).isEmpty();
            assertThat(result.getSummary().getAddedLines()).isEqualTo(0);
            assertThat(result.getSummary().getRemovedLines()).isEqualTo(0);
            assertThat(result.getSummary().getModifiedLines()).isEqualTo(0);
        }

        @Test
        @DisplayName("should handle empty from content")
        void shouldHandleEmptyFromContent() {
            setupPermissionMocks();
            DocumentVersion from = makeVersion(1L, "1.0", "", "markdown");
            DocumentVersion to = makeVersion(2L, "1.1", "new line", "markdown");
            when(documentVersionMapper.findByDocumentIdAndVersion(DOCUMENT_ID, "1.0")).thenReturn(from);
            when(documentVersionMapper.findByDocumentIdAndVersion(DOCUMENT_ID, "1.1")).thenReturn(to);

            VersionDiffResult result = documentVersionService.compareVersions(DOCUMENT_ID, "1.0", "1.1", USER_ID);

            assertThat(result.getSummary().getAddedLines()).isEqualTo(1);
        }

        @Test
        @DisplayName("should handle empty to content")
        void shouldHandleEmptyToContent() {
            setupPermissionMocks();
            DocumentVersion from = makeVersion(1L, "1.0", "old line", "markdown");
            DocumentVersion to = makeVersion(2L, "1.1", "", "markdown");
            when(documentVersionMapper.findByDocumentIdAndVersion(DOCUMENT_ID, "1.0")).thenReturn(from);
            when(documentVersionMapper.findByDocumentIdAndVersion(DOCUMENT_ID, "1.1")).thenReturn(to);

            VersionDiffResult result = documentVersionService.compareVersions(DOCUMENT_ID, "1.0", "1.1", USER_ID);

            assertThat(result.getSummary().getRemovedLines()).isEqualTo(1);
        }

        @Test
        @DisplayName("should return metadata diff for non-text content")
        void shouldReturnMetadataDiff_forNonTextContent() {
            setupPermissionMocks();
            DocumentVersion from = makeVersion(1L, "1.0", null, "application/pdf");
            from.setFileSize(1024L);
            from.setContentHash("abc123");
            from.setTitle("Old Title");
            DocumentVersion to = makeVersion(2L, "1.1", null, "application/pdf");
            to.setFileSize(2048L);
            to.setContentHash("def456");
            to.setTitle("New Title");
            when(documentVersionMapper.findByDocumentIdAndVersion(DOCUMENT_ID, "1.0")).thenReturn(from);
            when(documentVersionMapper.findByDocumentIdAndVersion(DOCUMENT_ID, "1.1")).thenReturn(to);

            VersionDiffResult result = documentVersionService.compareVersions(DOCUMENT_ID, "1.0", "1.1", USER_ID);

            assertThat(result.isTextContent()).isFalse();
            assertThat(result.getSummary().getModifiedLines()).isGreaterThanOrEqualTo(3);
            assertThat(result.getChanges()).anyMatch(c -> c.getContent().contains("title"));
            assertThat(result.getChanges()).anyMatch(c -> c.getContent().contains("fileSize"));
            assertThat(result.getChanges()).anyMatch(c -> c.getContent().contains("contentHash"));
        }

        @Test
        @DisplayName("should return no metadata changes when metadata is identical")
        void shouldReturnNoChanges_forIdenticalMetadata() {
            setupPermissionMocks();
            DocumentVersion from = makeVersion(1L, "1.0", null, "application/pdf");
            from.setFileSize(1024L);
            from.setContentHash("abc123");
            from.setTitle("Title");
            DocumentVersion to = makeVersion(2L, "1.1", null, "application/pdf");
            to.setFileSize(1024L);
            to.setContentHash("abc123");
            to.setTitle("Title");
            when(documentVersionMapper.findByDocumentIdAndVersion(DOCUMENT_ID, "1.0")).thenReturn(from);
            when(documentVersionMapper.findByDocumentIdAndVersion(DOCUMENT_ID, "1.1")).thenReturn(to);

            VersionDiffResult result = documentVersionService.compareVersions(DOCUMENT_ID, "1.0", "1.1", USER_ID);

            assertThat(result.isTextContent()).isFalse();
            assertThat(result.getChanges()).isEmpty();
            assertThat(result.getSummary().getModifiedLines()).isEqualTo(0);
        }

        @Test
        @DisplayName("should handle html content type as text")
        void shouldHandleHtml_asTextContent() {
            setupPermissionMocks();
            DocumentVersion from = makeVersion(1L, "1.0", "<p>old</p>", "html");
            DocumentVersion to = makeVersion(2L, "1.1", "<p>new</p>", "html");
            when(documentVersionMapper.findByDocumentIdAndVersion(DOCUMENT_ID, "1.0")).thenReturn(from);
            when(documentVersionMapper.findByDocumentIdAndVersion(DOCUMENT_ID, "1.1")).thenReturn(to);

            VersionDiffResult result = documentVersionService.compareVersions(DOCUMENT_ID, "1.0", "1.1", USER_ID);

            assertThat(result.isTextContent()).isTrue();
        }

        @Test
        @DisplayName("should handle rich_text content type as text")
        void shouldHandleRichText_asTextContent() {
            setupPermissionMocks();
            DocumentVersion from = makeVersion(1L, "1.0", "old", "rich_text");
            DocumentVersion to = makeVersion(2L, "1.1", "new", "rich_text");
            when(documentVersionMapper.findByDocumentIdAndVersion(DOCUMENT_ID, "1.0")).thenReturn(from);
            when(documentVersionMapper.findByDocumentIdAndVersion(DOCUMENT_ID, "1.1")).thenReturn(to);

            VersionDiffResult result = documentVersionService.compareVersions(DOCUMENT_ID, "1.0", "1.1", USER_ID);

            assertThat(result.isTextContent()).isTrue();
        }

        @Test
        @DisplayName("should fall back to metadata diff when text content is null")
        void shouldFallBackToMetadata_whenTextContentNull() {
            setupPermissionMocks();
            DocumentVersion from = makeVersion(1L, "1.0", null, "markdown");
            DocumentVersion to = makeVersion(2L, "1.1", "some content", "markdown");
            when(documentVersionMapper.findByDocumentIdAndVersion(DOCUMENT_ID, "1.0")).thenReturn(from);
            when(documentVersionMapper.findByDocumentIdAndVersion(DOCUMENT_ID, "1.1")).thenReturn(to);

            VersionDiffResult result = documentVersionService.compareVersions(DOCUMENT_ID, "1.0", "1.1", USER_ID);

            // When fromContent is null, it falls back to metadata diff
            assertThat(result.isTextContent()).isFalse();
        }

        @Test
        @DisplayName("should detect multiple additions and removals")
        void shouldDetectMultipleChanges() {
            setupPermissionMocks();
            String fromContent = "line1\nline2\nline3\nline4";
            String toContent = "line1\nline2a\nline3\nline5";
            DocumentVersion from = makeVersion(1L, "1.0", fromContent, "markdown");
            DocumentVersion to = makeVersion(2L, "1.1", toContent, "markdown");
            when(documentVersionMapper.findByDocumentIdAndVersion(DOCUMENT_ID, "1.0")).thenReturn(from);
            when(documentVersionMapper.findByDocumentIdAndVersion(DOCUMENT_ID, "1.1")).thenReturn(to);

            VersionDiffResult result = documentVersionService.compareVersions(DOCUMENT_ID, "1.0", "1.1", USER_ID);

            assertThat(result.isTextContent()).isTrue();
            assertThat(result.getChanges()).isNotEmpty();
            assertThat(result.getSummary().getAddedLines() + result.getSummary().getRemovedLines())
                    .isGreaterThan(0);
        }
    }

    @Nested
    @DisplayName("autoCreateVersion 自动创建版本测试")
    class AutoCreateVersionTests {

        @Test
        @DisplayName("should auto create version when user is document creator")
        void shouldAutoCreateVersion_whenUserIsCreator() {
            when(documentMapper.selectById(DOCUMENT_ID)).thenReturn(testDocument);

            String version = documentVersionService.autoCreateVersion(DOCUMENT_ID, "changelog", USER_ID);

            assertThat(version).isEqualTo("1.0");
            verify(documentVersionMapper, times(1)).clearCurrentFlag(DOCUMENT_ID);
            verify(documentVersionMapper, times(1)).insert(any(DocumentVersion.class));
        }

        @Test
        @DisplayName("should auto create version when user is project admin")
        void shouldAutoCreateVersion_whenUserIsProjectAdmin() {
            Document doc = new Document();
            doc.setId(DOCUMENT_ID);
            doc.setProjectId(PROJECT_ID);
            doc.setCreatorId(200L); // 别人创建的
            when(documentMapper.selectById(DOCUMENT_ID)).thenReturn(doc);
            when(permissionService.isProjectAdmin(USER_ID, PROJECT_ID)).thenReturn(true);

            String version = documentVersionService.autoCreateVersion(DOCUMENT_ID, "changelog", USER_ID);

            assertThat(version).isEqualTo("1.0");
            verify(documentVersionMapper, times(1)).clearCurrentFlag(DOCUMENT_ID);
            verify(documentVersionMapper, times(1)).insert(any(DocumentVersion.class));
        }

        @Test
        @DisplayName("should throw BusinessException when user has no permission")
        void shouldThrow_whenUserHasNoPermission() {
            Document doc = new Document();
            doc.setId(DOCUMENT_ID);
            doc.setProjectId(PROJECT_ID);
            doc.setCreatorId(200L); // 别人创建的
            when(documentMapper.selectById(DOCUMENT_ID)).thenReturn(doc);
            when(permissionService.isProjectAdmin(USER_ID, PROJECT_ID)).thenReturn(false);

            assertThatThrownBy(() -> documentVersionService.autoCreateVersion(DOCUMENT_ID, "changelog", USER_ID))
                    .isInstanceOf(BusinessException.class)
                    .hasMessageContaining("只有文档创建者或项目管理员可以更新文档");
        }
    }
}
