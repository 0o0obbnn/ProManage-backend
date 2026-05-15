package com.promanage.service.impl;

import com.promanage.common.domain.ResultCode;
import com.promanage.common.exception.BusinessException;
import com.promanage.service.IProjectService;
import com.promanage.service.entity.Document;
import com.promanage.service.entity.FolderShare;
import com.promanage.service.entity.Project;
import com.promanage.service.mapper.DocumentMapper;
import com.promanage.service.service.IFolderShareService;
import com.promanage.service.service.IPermissionService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.BDDMockito.given;

@ExtendWith(MockitoExtension.class)
@DisplayName("DocumentPermissionService 单元测试")
class DocumentPermissionServiceTest {

    @Mock
    private IProjectService projectService;

    @Mock
    private IPermissionService permissionService;

    @Mock
    private DocumentMapper documentMapper;

    @Mock
    private IFolderShareService folderShareService;

    @InjectMocks
    private DocumentPermissionService documentPermissionService;

    // ====================================================================
    //  Existing tests (project-level permission checks)
    // ====================================================================

    @Test
    @DisplayName("项目成员可以访问文档")
    void shouldReturnDocument_whenDocumentExistsAndUserHasProjectAccess() {
        Long documentId = 1L;
        Long projectId = 10L;
        Long userId = 100L;

        Document document = new Document();
        document.setId(documentId);
        document.setProjectId(projectId);
        Project project = new Project();
        project.setId(projectId);

        given(documentMapper.selectById(documentId)).willReturn(document);
        given(permissionService.isProjectAdmin(userId, projectId)).willReturn(false);
        given(permissionService.isProjectMember(userId, projectId)).willReturn(true);

        assertThatCode(() -> documentPermissionService.validateDocumentAccess(documentId, userId))
                .doesNotThrowAnyException();
    }

    @Test
    @DisplayName("文档不存在时抛出 NOT_FOUND")
    void shouldThrowNotFoundException_whenDocumentNotFound() {
        Long documentId = 2L;
        Long userId = 100L;

        given(documentMapper.selectById(documentId)).willReturn(null);

        assertThatThrownBy(() -> documentPermissionService.validateDocumentAccess(documentId, userId))
                .isInstanceOf(BusinessException.class)
                .extracting("code")
                .isEqualTo(ResultCode.NOT_FOUND.getCode());
    }

    @Test
    @DisplayName("无项目权限且无文件夹分享时抛出 FORBIDDEN")
    void shouldThrowForbiddenException_whenUserHasNoProjectAccess() {
        Long documentId = 3L;
        Long projectId = 20L;
        Long userId = 200L;
        Long folderId = 50L;

        Document document = new Document();
        document.setId(documentId);
        document.setProjectId(projectId);
        document.setFolderId(folderId);
        Project project = new Project();
        project.setId(projectId);

        given(documentMapper.selectById(documentId)).willReturn(document);
        given(permissionService.isProjectAdmin(userId, projectId)).willReturn(false);
        given(permissionService.isProjectMember(userId, projectId)).willReturn(false);
        given(folderShareService.hasFolderPermission(userId, folderId, "READ")).willReturn(false);

        assertThatThrownBy(() -> documentPermissionService.validateDocumentAccess(documentId, userId))
                .isInstanceOf(BusinessException.class)
                .extracting("code")
                .isEqualTo(ResultCode.FORBIDDEN.getCode());
    }

    // ====================================================================
    //  Folder share permission tests
    // ====================================================================

    @Nested
    @DisplayName("文件夹分享 READ 权限 - 文档读取")
    class FolderShareReadTests {

        @Test
        @DisplayName("文件夹 READ 分享允许读取文档")
        void folderReadShare_allowsDocumentRead() {
            Long documentId = 10L;
            Long projectId = 100L;
            Long folderId = 50L;
            Long userId = 200L;

            Document document = new Document();
            document.setId(documentId);
            document.setProjectId(projectId);
            document.setFolderId(folderId);

            given(documentMapper.selectById(documentId)).willReturn(document);
            given(permissionService.isProjectAdmin(userId, projectId)).willReturn(false);
            given(permissionService.isProjectMember(userId, projectId)).willReturn(false);
            given(folderShareService.hasFolderPermission(userId, folderId, "READ")).willReturn(true);

            assertThatCode(() -> documentPermissionService.validateDocumentAccess(documentId, userId))
                    .doesNotThrowAnyException();
        }

        @Test
        @DisplayName("文件夹 READ 分享不允许更新文档")
        void folderReadShare_deniesDocumentUpdate() {
            Long documentId = 10L;
            Long projectId = 100L;
            Long folderId = 50L;
            Long userId = 200L;

            Document document = new Document();
            document.setId(documentId);
            document.setProjectId(projectId);
            document.setFolderId(folderId);
            document.setCreatorId(999L); // not the user

            given(documentMapper.selectById(documentId)).willReturn(document);
            given(permissionService.isProjectAdmin(userId, projectId)).willReturn(false);
            given(folderShareService.hasFolderPermission(userId, folderId, "WRITE")).willReturn(false);

            assertThatThrownBy(() -> documentPermissionService.validateDocumentUpdateAccess(documentId, userId))
                    .isInstanceOf(BusinessException.class)
                    .extracting("code")
                    .isEqualTo(ResultCode.FORBIDDEN.getCode());
        }
    }

    @Nested
    @DisplayName("文件夹分享 WRITE 权限 - 文档更新")
    class FolderShareWriteTests {

        @Test
        @DisplayName("文件夹 WRITE 分享允许更新文档")
        void folderWriteShare_allowsDocumentUpdate() {
            Long documentId = 10L;
            Long projectId = 100L;
            Long folderId = 50L;
            Long userId = 200L;

            Document document = new Document();
            document.setId(documentId);
            document.setProjectId(projectId);
            document.setFolderId(folderId);
            document.setCreatorId(999L); // not the user

            given(documentMapper.selectById(documentId)).willReturn(document);
            given(permissionService.isProjectAdmin(userId, projectId)).willReturn(false);
            given(folderShareService.hasFolderPermission(userId, folderId, "WRITE")).willReturn(true);

            assertThatCode(() -> documentPermissionService.validateDocumentUpdateAccess(documentId, userId))
                    .doesNotThrowAnyException();
        }

        @Test
        @DisplayName("文件夹 WRITE 分享也允许读取文档")
        void folderWriteShare_allowsDocumentRead() {
            Long documentId = 10L;
            Long projectId = 100L;
            Long folderId = 50L;
            Long userId = 200L;

            Document document = new Document();
            document.setId(documentId);
            document.setProjectId(projectId);
            document.setFolderId(folderId);

            given(documentMapper.selectById(documentId)).willReturn(document);
            given(permissionService.isProjectAdmin(userId, projectId)).willReturn(false);
            given(permissionService.isProjectMember(userId, projectId)).willReturn(false);
            given(folderShareService.hasFolderPermission(userId, folderId, "READ")).willReturn(true);

            assertThatCode(() -> documentPermissionService.validateDocumentAccess(documentId, userId))
                    .doesNotThrowAnyException();
        }
    }

    @Nested
    @DisplayName("过期分享 - 被忽略")
    class ExpiredShareTests {

        @Test
        @DisplayName("过期分享不允许读取文档（hasFolderPermission 返回 false）")
        void expiredShare_deniesRead() {
            Long documentId = 10L;
            Long projectId = 100L;
            Long folderId = 50L;
            Long userId = 200L;

            Document document = new Document();
            document.setId(documentId);
            document.setProjectId(projectId);
            document.setFolderId(folderId);

            given(documentMapper.selectById(documentId)).willReturn(document);
            given(permissionService.isProjectAdmin(userId, projectId)).willReturn(false);
            given(permissionService.isProjectMember(userId, projectId)).willReturn(false);
            // FolderShareServiceImpl.hasFolderPermission returns false for expired shares
            given(folderShareService.hasFolderPermission(userId, folderId, "READ")).willReturn(false);

            assertThatThrownBy(() -> documentPermissionService.validateDocumentAccess(documentId, userId))
                    .isInstanceOf(BusinessException.class)
                    .extracting("code")
                    .isEqualTo(ResultCode.FORBIDDEN.getCode());
        }

        @Test
        @DisplayName("过期分享不允许更新文档（hasFolderPermission 返回 false）")
        void expiredShare_deniesUpdate() {
            Long documentId = 10L;
            Long projectId = 100L;
            Long folderId = 50L;
            Long userId = 200L;

            Document document = new Document();
            document.setId(documentId);
            document.setProjectId(projectId);
            document.setFolderId(folderId);
            document.setCreatorId(999L);

            given(documentMapper.selectById(documentId)).willReturn(document);
            given(permissionService.isProjectAdmin(userId, projectId)).willReturn(false);
            given(folderShareService.hasFolderPermission(userId, folderId, "WRITE")).willReturn(false);

            assertThatThrownBy(() -> documentPermissionService.validateDocumentUpdateAccess(documentId, userId))
                    .isInstanceOf(BusinessException.class)
                    .extracting("code")
                    .isEqualTo(ResultCode.FORBIDDEN.getCode());
        }
    }

    @Nested
    @DisplayName("外部分享令牌 - 只读 unless explicitly WRITE")
    class ExternalShareTokenTests {

        @Test
        @DisplayName("外部分享令牌 READ 权限允许读取文档")
        void externalShareToken_readPermission_allowsRead() {
            Long documentId = 10L;
            Long folderId = 50L;
            String token = "abc123";

            FolderShare share = new FolderShare();
            share.setShareToken(token);
            share.setFolderId(folderId);
            share.setPermissionLevel("READ");
            share.setExpiresAt(LocalDateTime.now().plusDays(1));

            Document document = new Document();
            document.setId(documentId);
            document.setFolderId(folderId);

            given(folderShareService.validateShareAccess(token)).willReturn(share);
            given(documentMapper.selectById(documentId)).willReturn(document);

            FolderShare result = documentPermissionService.validateExternalShareAccess(documentId, token);

            assertThat(result).isNotNull();
            assertThat(result.getPermissionLevel()).isEqualTo("READ");
        }

        @Test
        @DisplayName("外部分享令牌 READ 权限不包含写入能力（权限级别由调用方判断）")
        void externalShareToken_readPermission_reportsReadOnly() {
            Long documentId = 10L;
            Long folderId = 50L;
            String token = "abc123";

            FolderShare share = new FolderShare();
            share.setShareToken(token);
            share.setFolderId(folderId);
            share.setPermissionLevel("READ");
            share.setExpiresAt(LocalDateTime.now().plusDays(1));

            Document document = new Document();
            document.setId(documentId);
            document.setFolderId(folderId);

            given(folderShareService.validateShareAccess(token)).willReturn(share);
            given(documentMapper.selectById(documentId)).willReturn(document);

            FolderShare result = documentPermissionService.validateExternalShareAccess(documentId, token);

            // Callers check the permissionLevel to decide read vs write
            assertThat(result.getPermissionLevel()).isEqualTo("READ");
            // "WRITE".compareTo("READ") would fail - this is how callers enforce read-only
        }

        @Test
        @DisplayName("外部分享令牌 WRITE 权限明确允许写入")
        void externalShareToken_writePermission_allowsWrite() {
            Long documentId = 10L;
            Long folderId = 50L;
            String token = "abc123";

            FolderShare share = new FolderShare();
            share.setShareToken(token);
            share.setFolderId(folderId);
            share.setPermissionLevel("WRITE");
            share.setExpiresAt(LocalDateTime.now().plusDays(1));

            Document document = new Document();
            document.setId(documentId);
            document.setFolderId(folderId);

            given(folderShareService.validateShareAccess(token)).willReturn(share);
            given(documentMapper.selectById(documentId)).willReturn(document);

            FolderShare result = documentPermissionService.validateExternalShareAccess(documentId, token);

            assertThat(result.getPermissionLevel()).isEqualTo("WRITE");
        }

        @Test
        @DisplayName("外部分享令牌不匹配文档所在文件夹时抛出 FORBIDDEN")
        void externalShareToken_wrongFolder_throwsForbidden() {
            Long documentId = 10L;
            Long folderId = 50L;
            Long wrongFolderId = 99L;
            String token = "abc123";

            FolderShare share = new FolderShare();
            share.setShareToken(token);
            share.setFolderId(wrongFolderId);
            share.setPermissionLevel("READ");
            share.setExpiresAt(LocalDateTime.now().plusDays(1));

            Document document = new Document();
            document.setId(documentId);
            document.setFolderId(folderId);

            given(folderShareService.validateShareAccess(token)).willReturn(share);
            given(documentMapper.selectById(documentId)).willReturn(document);

            assertThatThrownBy(() -> documentPermissionService.validateExternalShareAccess(documentId, token))
                    .isInstanceOf(BusinessException.class)
                    .extracting("code")
                    .isEqualTo(ResultCode.FORBIDDEN.getCode());
        }

        @Test
        @DisplayName("过期的外部分享令牌由 validateShareAccess 抛出 FORBIDDEN")
        void externalShareToken_expired_throwsForbidden() {
            String token = "expired123";

            given(folderShareService.validateShareAccess(token))
                    .willThrow(new BusinessException(ResultCode.FORBIDDEN, "分享链接已过期"));

            assertThatThrownBy(() -> documentPermissionService.validateExternalShareAccess(10L, token))
                    .isInstanceOf(BusinessException.class)
                    .extracting("code")
                    .isEqualTo(ResultCode.FORBIDDEN.getCode());
        }
    }

    @Nested
    @DisplayName("项目管理员 - 始终通过权限检查")
    class ProjectAdminTests {

        @Test
        @DisplayName("项目管理员始终可以读取文档（跳过文件夹分享检查）")
        void projectAdmin_canRead_withoutFolderShare() {
            Long documentId = 10L;
            Long projectId = 100L;
            Long folderId = 50L;
            Long userId = 200L;

            Document document = new Document();
            document.setId(documentId);
            document.setProjectId(projectId);
            document.setFolderId(folderId);

            given(documentMapper.selectById(documentId)).willReturn(document);
            given(permissionService.isProjectAdmin(userId, projectId)).willReturn(true);

            assertThatCode(() -> documentPermissionService.validateDocumentAccess(documentId, userId))
                    .doesNotThrowAnyException();
        }

        @Test
        @DisplayName("项目管理员始终可以更新文档（跳过文件夹分享检查）")
        void projectAdmin_canUpdate_withoutFolderShare() {
            Long documentId = 10L;
            Long projectId = 100L;
            Long folderId = 50L;
            Long userId = 200L;

            Document document = new Document();
            document.setId(documentId);
            document.setProjectId(projectId);
            document.setFolderId(folderId);
            document.setCreatorId(999L); // not the admin user

            given(documentMapper.selectById(documentId)).willReturn(document);
            given(permissionService.isProjectAdmin(userId, projectId)).willReturn(true);

            assertThatCode(() -> documentPermissionService.validateDocumentUpdateAccess(documentId, userId))
                    .doesNotThrowAnyException();
        }
    }
}
