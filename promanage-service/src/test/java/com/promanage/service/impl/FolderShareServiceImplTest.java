package com.promanage.service.impl;

import com.promanage.common.domain.ResultCode;
import com.promanage.common.exception.BusinessException;
import com.promanage.service.entity.FolderShare;
import com.promanage.service.mapper.FolderShareMapper;
import com.promanage.service.IPermissionService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.BDDMockito.given;

@ExtendWith(MockitoExtension.class)
@DisplayName("FolderShareServiceImpl 单元测试")
class FolderShareServiceImplTest {

    @Mock
    private FolderShareMapper folderShareMapper;

    @Mock
    private IPermissionService permissionService;

    @InjectMocks
    private FolderShareServiceImpl folderShareService;

    @Nested
    @DisplayName("hasFolderPermission - 文件夹分享权限检查")
    class HasFolderPermissionTests {

        @Test
        @DisplayName("READ 分享允许读取文档")
        void readShare_allowsRead() {
            Long userId = 100L;
            Long folderId = 10L;

            FolderShare readShare = new FolderShare();
            readShare.setFolderId(folderId);
            readShare.setSharedWithUserId(userId);
            readShare.setPermissionLevel("READ");
            readShare.setExpiresAt(null);

            given(folderShareMapper.findByFolderId(folderId)).willReturn(List.of(readShare));

            boolean result = folderShareService.hasFolderPermission(userId, folderId, "READ");

            assertThat(result).isTrue();
        }

        @Test
        @DisplayName("READ 分享不允许更新文档")
        void readShare_deniesWrite() {
            Long userId = 100L;
            Long folderId = 10L;

            FolderShare readShare = new FolderShare();
            readShare.setFolderId(folderId);
            readShare.setSharedWithUserId(userId);
            readShare.setPermissionLevel("READ");
            readShare.setExpiresAt(null);

            given(folderShareMapper.findByFolderId(folderId)).willReturn(List.of(readShare));

            boolean result = folderShareService.hasFolderPermission(userId, folderId, "WRITE");

            assertThat(result).isFalse();
        }

        @Test
        @DisplayName("WRITE 分享允许更新文档")
        void writeShare_allowsWrite() {
            Long userId = 100L;
            Long folderId = 10L;

            FolderShare writeShare = new FolderShare();
            writeShare.setFolderId(folderId);
            writeShare.setSharedWithUserId(userId);
            writeShare.setPermissionLevel("WRITE");
            writeShare.setExpiresAt(null);

            given(folderShareMapper.findByFolderId(folderId)).willReturn(List.of(writeShare));

            boolean result = folderShareService.hasFolderPermission(userId, folderId, "WRITE");

            assertThat(result).isTrue();
        }

        @Test
        @DisplayName("WRITE 分享也允许读取文档（权限层级满足）")
        void writeShare_allowsRead() {
            Long userId = 100L;
            Long folderId = 10L;

            FolderShare writeShare = new FolderShare();
            writeShare.setFolderId(folderId);
            writeShare.setSharedWithUserId(userId);
            writeShare.setPermissionLevel("WRITE");
            writeShare.setExpiresAt(null);

            given(folderShareMapper.findByFolderId(folderId)).willReturn(List.of(writeShare));

            boolean result = folderShareService.hasFolderPermission(userId, folderId, "READ");

            assertThat(result).isTrue();
        }

        @Test
        @DisplayName("过期的分享被忽略")
        void expiredShare_isIgnored() {
            Long userId = 100L;
            Long folderId = 10L;

            FolderShare expiredShare = new FolderShare();
            expiredShare.setFolderId(folderId);
            expiredShare.setSharedWithUserId(userId);
            expiredShare.setPermissionLevel("WRITE");
            expiredShare.setExpiresAt(LocalDateTime.now().minusHours(1));

            given(folderShareMapper.findByFolderId(folderId)).willReturn(List.of(expiredShare));

            boolean result = folderShareService.hasFolderPermission(userId, folderId, "READ");

            assertThat(result).isFalse();
        }

        @Test
        @DisplayName("分享给其他用户的记录不匹配当前用户")
        void shareForOtherUser_doesNotMatch() {
            Long userId = 100L;
            Long otherUserId = 200L;
            Long folderId = 10L;

            FolderShare otherShare = new FolderShare();
            otherShare.setFolderId(folderId);
            otherShare.setSharedWithUserId(otherUserId);
            otherShare.setPermissionLevel("WRITE");
            otherShare.setExpiresAt(null);

            given(folderShareMapper.findByFolderId(folderId)).willReturn(List.of(otherShare));

            boolean result = folderShareService.hasFolderPermission(userId, folderId, "READ");

            assertThat(result).isFalse();
        }

        @Test
        @DisplayName("无分享记录时返回 false")
        void noShares_returnsFalse() {
            Long userId = 100L;
            Long folderId = 10L;

            given(folderShareMapper.findByFolderId(folderId)).willReturn(Collections.emptyList());

            boolean result = folderShareService.hasFolderPermission(userId, folderId, "READ");

            assertThat(result).isFalse();
        }

        @Test
        @DisplayName("ADMIN 分享允许所有操作")
        void adminShare_allowsAll() {
            Long userId = 100L;
            Long folderId = 10L;

            FolderShare adminShare = new FolderShare();
            adminShare.setFolderId(folderId);
            adminShare.setSharedWithUserId(userId);
            adminShare.setPermissionLevel("ADMIN");
            adminShare.setExpiresAt(null);

            given(folderShareMapper.findByFolderId(folderId)).willReturn(List.of(adminShare));

            assertThat(folderShareService.hasFolderPermission(userId, folderId, "READ")).isTrue();
            assertThat(folderShareService.hasFolderPermission(userId, folderId, "WRITE")).isTrue();
            assertThat(folderShareService.hasFolderPermission(userId, folderId, "ADMIN")).isTrue();
        }

        @Test
        @DisplayName("混合场景：过期分享被忽略，有效分享生效")
        void mixedExpiredAndValid_picksValid() {
            Long userId = 100L;
            Long folderId = 10L;

            FolderShare expiredShare = new FolderShare();
            expiredShare.setFolderId(folderId);
            expiredShare.setSharedWithUserId(userId);
            expiredShare.setPermissionLevel("READ");
            expiredShare.setExpiresAt(LocalDateTime.now().minusDays(1));

            FolderShare validShare = new FolderShare();
            validShare.setFolderId(folderId);
            validShare.setSharedWithUserId(userId);
            validShare.setPermissionLevel("WRITE");
            validShare.setExpiresAt(LocalDateTime.now().plusDays(1));

            given(folderShareMapper.findByFolderId(folderId)).willReturn(List.of(expiredShare, validShare));

            assertThat(folderShareService.hasFolderPermission(userId, folderId, "WRITE")).isTrue();
        }
    }

    @Nested
    @DisplayName("validateShareAccess - 外部分享令牌验证")
    class ValidateShareAccessTests {

        @Test
        @DisplayName("有效令牌返回分享记录")
        void validToken_returnsShare() {
            String token = "abc123";
            FolderShare share = new FolderShare();
            share.setShareToken(token);
            share.setPermissionLevel("READ");
            share.setExpiresAt(LocalDateTime.now().plusDays(1));

            given(folderShareMapper.findByShareToken(token)).willReturn(share);

            FolderShare result = folderShareService.validateShareAccess(token);

            assertThat(result).isNotNull();
            assertThat(result.getShareToken()).isEqualTo(token);
        }

        @Test
        @DisplayName("无效令牌抛出 NOT_FOUND")
        void invalidToken_throwsNotFound() {
            given(folderShareMapper.findByShareToken("bad")).willReturn(null);

            assertThatThrownBy(() -> folderShareService.validateShareAccess("bad"))
                    .isInstanceOf(BusinessException.class)
                    .extracting("code")
                    .isEqualTo(ResultCode.NOT_FOUND.getCode());
        }

        @Test
        @DisplayName("过期令牌抛出 FORBIDDEN")
        void expiredToken_throwsForbidden() {
            FolderShare expired = new FolderShare();
            expired.setShareToken("expired");
            expired.setExpiresAt(LocalDateTime.now().minusHours(1));

            given(folderShareMapper.findByShareToken("expired")).willReturn(expired);

            assertThatThrownBy(() -> folderShareService.validateShareAccess("expired"))
                    .isInstanceOf(BusinessException.class)
                    .extracting("code")
                    .isEqualTo(ResultCode.FORBIDDEN.getCode());
        }
    }

    @Nested
    @DisplayName("createShare - 创建分享")
    class CreateShareTests {

        @Test
        @DisplayName("无效权限级别抛出异常")
        void invalidPermissionLevel_throwsException() {
            assertThatThrownBy(() -> folderShareService.createShare(1L, 1L, 2L, "INVALID", null))
                    .isInstanceOf(BusinessException.class)
                    .extracting("code")
                    .isEqualTo(ResultCode.PARAM_ERROR.getCode());
        }

        @Test
        @DisplayName("创建外部分享时无效权限级别抛出异常")
        void createExternalShare_invalidPermissionLevel_throws() {
            assertThatThrownBy(() -> folderShareService.createExternalShare(1L, 1L, "EXECUTE", null))
                    .isInstanceOf(BusinessException.class)
                    .extracting("code")
                    .isEqualTo(ResultCode.PARAM_ERROR.getCode());
        }
    }

    @Nested
    @DisplayName("revokeShare - 撤销分享")
    class RevokeShareTests {

        @Test
        @DisplayName("正常撤销分享")
        void revokeShare_success() {
            Long shareId = 1L;
            Long folderId = 10L;
            FolderShare share = new FolderShare();
            share.setId(shareId);
            share.setFolderId(folderId);

            given(folderShareMapper.selectById(shareId)).willReturn(share);

            folderShareService.revokeShare(folderId, shareId);

            org.mockito.Mockito.verify(folderShareMapper).deleteById(shareId);
        }

        @Test
        @DisplayName("撤销分享时记录不存在抛出 NOT_FOUND")
        void revokeShare_notFound_throwsException() {
            Long shareId = 999L;
            Long folderId = 10L;

            given(folderShareMapper.selectById(shareId)).willReturn(null);

            assertThatThrownBy(() -> folderShareService.revokeShare(folderId, shareId))
                    .isInstanceOf(BusinessException.class)
                    .extracting("code")
                    .isEqualTo(ResultCode.NOT_FOUND.getCode());
        }

        @Test
        @DisplayName("撤销分享时 folderId 不一致抛出 FORBIDDEN")
        void revokeShare_wrongFolder_throwsException() {
            Long shareId = 1L;
            Long folderId = 10L;
            Long anotherFolderId = 20L;
            FolderShare share = new FolderShare();
            share.setId(shareId);
            share.setFolderId(folderId);

            given(folderShareMapper.selectById(shareId)).willReturn(share);

            assertThatThrownBy(() -> folderShareService.revokeShare(anotherFolderId, shareId))
                    .isInstanceOf(BusinessException.class)
                    .extracting("code")
                    .isEqualTo(ResultCode.FORBIDDEN.getCode());
        }
    }
}
