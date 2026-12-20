package com.promanage.api.controller;
import com.promanage.api.dto.request.CreateExternalShareRequest;
import com.promanage.api.dto.request.CreateFolderShareRequest;
import jakarta.validation.Valid;

import com.promanage.common.domain.Result;
import com.promanage.infrastructure.security.SecurityUtils;
import com.promanage.service.entity.FolderShare;
import com.promanage.service.IFolderShareService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@Slf4j
@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
@Tag(name = "文件夹分享", description = "文件夹级分享和外部访问控制")
public class FolderShareController {

    private final IFolderShareService folderShareService;

    @PostMapping("/folders/{folderId}/shares")
    @PreAuthorize("@documentPermissionService.canManageFolderShare(authentication.principal.id, #folderId) or hasRole('SUPER_ADMIN')")
    @Operation(summary = "创建文件夹分享", description = "为指定文件夹创建内部用户分享")
    public Result<FolderShare> createShare(
            @PathVariable final Long folderId,
            @Valid @RequestBody final CreateFolderShareRequest body) {
        final Long currentUserId = currentUserId();
        final String permissionLevel = body.getPermissionLevel() != null ? body.getPermissionLevel() : "READ";

        final FolderShare share = folderShareService.createShare(
                folderId, currentUserId, body.getSharedWithUserId(), permissionLevel, body.getExpiresAt());
        return Result.success(share);
    }

    @PostMapping("/folders/{folderId}/shares/external")
    @PreAuthorize("@documentPermissionService.canManageFolderShare(authentication.principal.id, #folderId) or hasRole('SUPER_ADMIN')")
    @Operation(summary = "创建外部分享链接", description = "生成外部可访问的分享链接")
    public Result<Map<String, String>> createExternalShare(
            @PathVariable final Long folderId,
            @Valid @RequestBody final CreateExternalShareRequest body) {
        final Long currentUserId = currentUserId();
        final String permissionLevel = body.getPermissionLevel() != null ? body.getPermissionLevel() : "READ";
        final String expiresAt = body.getExpiresAt();

        final FolderShare share = folderShareService.createExternalShare(
                folderId, currentUserId, permissionLevel, expiresAt);
        return Result.success(Map.of("shareToken", share.getShareToken()));
    }

    @GetMapping("/folders/{folderId}/shares")
    @PreAuthorize("@documentPermissionService.canManageFolderShare(authentication.principal.id, #folderId) or hasRole('SUPER_ADMIN')")
    @Operation(summary = "查询文件夹分享列表")
    public Result<List<FolderShare>> getShares(@PathVariable final Long folderId) {
        return Result.success(folderShareService.getSharesByFolder(folderId));
    }

    @DeleteMapping("/folders/{folderId}/shares/{shareId}")
    @PreAuthorize("@documentPermissionService.canManageFolderShare(authentication.principal.id, #folderId) or hasRole('SUPER_ADMIN')")
    @Operation(summary = "撤销分享")
    public Result<Void> revokeShare(@PathVariable final Long folderId, @PathVariable final Long shareId) {
        folderShareService.revokeShare(folderId, shareId);
        return Result.success(null);
    }

    @GetMapping("/shares/{token}")
    @PreAuthorize("permitAll()")
    @Operation(summary = "通过令牌访问", description = "外部用户通过分享令牌验证访问权限")
    public Result<FolderShare> accessByToken(@PathVariable final String token) {
        return Result.success(folderShareService.validateShareAccess(token));
    }

    @GetMapping("/shares/my")
    @PreAuthorize("isAuthenticated()")
    @Operation(summary = "查询我收到的分享")
    public Result<List<FolderShare>> myShares() {
        final Long userId = currentUserId();
        return Result.success(folderShareService.getSharesByUser(userId));
    }

    private Long currentUserId() {
        return SecurityUtils.getCurrentUserId()
                .orElseThrow(() -> new com.promanage.common.exception.BusinessException(
                        com.promanage.common.domain.ResultCode.UNAUTHORIZED, "用户未登录"));
    }
}
