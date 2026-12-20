package com.promanage.api.controller;

import com.promanage.api.dto.response.DocumentDetailResponse;
import com.promanage.api.dto.response.DocumentUserSummary;
import com.promanage.api.dto.response.DocumentVersionResponse;
import com.promanage.api.dto.response.PaginatedDataResponse;
import com.promanage.api.dto.response.VersionDiffResponse;
import com.promanage.common.domain.Result;
import com.promanage.service.dto.VersionDiffResult;
import com.promanage.common.entity.User;
import com.promanage.infrastructure.security.RequirePermission;
import com.promanage.infrastructure.security.SecurityUtils;
import com.promanage.service.entity.Document;
import com.promanage.service.entity.DocumentVersion;
import com.promanage.service.IDocumentService;
import com.promanage.service.IDocumentVersionService;
import com.promanage.service.IUserService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.authentication.AuthenticationCredentialsNotFoundException;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Slf4j
@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
@Tag(name = "文档版本", description = "文档版本历史、回滚、差异比较")
public class DocumentVersionController {

    private final IDocumentVersionService documentVersionService;
    private final IDocumentService documentService;
    private final IUserService userService;

    @GetMapping("/documents/{documentId}/versions")
    @Operation(summary = "获取文档版本历史", description = "获取文档的所有版本信息")
    @RequirePermission("document:view")
    @PreAuthorize("hasAuthority('document:view')")
    public ResponseEntity<Result<PaginatedDataResponse<DocumentVersionResponse>>> getDocumentVersions(
            @PathVariable final Long documentId,
            @RequestParam(defaultValue = "1") final Integer page,
            @RequestParam(defaultValue = "20") final Integer size) {

        final Long currentUserId = currentUserId();
        List<DocumentVersion> versions;
        try {
            versions = documentVersionService.listVersions(documentId, currentUserId);
        } catch (Exception ex) {
            log.warn("获取文档版本降级为空列表, documentId={}, userId={}, err={}", documentId, currentUserId, ex.getMessage());
            versions = Collections.emptyList();
        }
        final int total = versions != null ? versions.size() : 0;
        if (total == 0) {
            final PaginatedDataResponse<DocumentVersionResponse> empty = PaginatedDataResponse.<DocumentVersionResponse>builder()
                    .data(Collections.emptyList())
                    .total(0L)
                    .page(1)
                    .pageSize(size != null ? size : 20)
                    .totalPages(0)
                    .hasNext(false)
                    .hasPrevious(false)
                    .build();
            return ResponseEntity.ok(Result.success(empty));
        }

        final int pageNumber = (page == null || page < 1) ? 1 : page;
        final int pageSize = (size == null || size < 1) ? 20 : size;
        final int fromIndex = Math.min((pageNumber - 1) * pageSize, total);
        final int toIndex = Math.min(fromIndex + pageSize, total);
        final List<DocumentVersion> pageItems = versions.subList(fromIndex, toIndex);

        final Set<Long> creatorIds = pageItems.stream()
                .map(DocumentVersion::getCreatorId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());

        final Map<Long, User> userMap = creatorIds.isEmpty()
                ? Collections.emptyMap()
                : userService.getByIds(new ArrayList<>(creatorIds));

        final List<DocumentVersionResponse> responseList = pageItems.stream()
                .map(version -> {
                    final User creator = userMap.get(version.getCreatorId());
                    DocumentUserSummary author = null;
                    if (creator != null) {
                        String displayName = creator.getRealName();
                        if (displayName == null || displayName.isBlank()) {
                            displayName = creator.getUsername();
                        }
                        author = DocumentUserSummary.builder()
                                .id(creator.getId())
                                .username(creator.getUsername())
                                .displayName(displayName)
                                .avatar(creator.getAvatar())
                                .build();
                    }
                    return DocumentVersionResponse.builder()
                            .id(version.getId())
                            .documentId(version.getDocumentId())
                            .version(version.getVersionNumber())
                            .title(version.getTitle())
                            .changeLog(version.getChangeLog())
                            .fileUrl(version.getFileUrl())
                            .fileSize(version.getFileSize())
                            .contentHash(version.getContentHash())
                            .creatorId(version.getCreatorId())
                            .creatorName(creator != null ? Objects.requireNonNullElse(creator.getRealName(), creator.getUsername()) : null)
                            .creatorAvatar(creator != null ? creator.getAvatar() : null)
                            .author(author)
                            .createTime(version.getCreateTime())
                            .isCurrent(version.getIsCurrent())
                            .build();
                })
                .collect(Collectors.toList());

        final int totalPages = pageSize == 0 ? 0 : (int) Math.ceil((double) total / pageSize);

        final PaginatedDataResponse<DocumentVersionResponse> pageResult = PaginatedDataResponse.<DocumentVersionResponse>builder()
                .data(responseList)
                .total((long) total)
                .page(pageNumber)
                .pageSize(pageSize)
                .totalPages(totalPages)
                .hasNext(pageNumber < totalPages)
                .hasPrevious(pageNumber > 1)
                .build();

        return ResponseEntity.ok(Result.success(pageResult));
    }

    @PostMapping("/documents/{documentId}/versions/{version}/restore")
    @Operation(summary = "恢复文档版本", description = "将文档恢复到指定版本")
    @PreAuthorize("@permissionService.canAccessDocument(authentication.principal.id, #documentId) or hasRole('SUPER_ADMIN')")
    public ResponseEntity<Result<DocumentDetailResponse>> restoreDocumentVersion(@PathVariable final Long documentId,
                                                                                @PathVariable final String version) {
        final Long currentUserId = currentUserId();
        final Document restored = documentVersionService.rollbackToVersion(documentId, version, currentUserId);
        final DocumentDetailResponse response = DocumentDetailResponse.fromEntity(restored);
        return ResponseEntity.ok(Result.success(response));
    }

    @PostMapping("/documents/{documentId}/versions/{versionId}/rollback")
    @Operation(summary = "回滚文档版本 (兼容接口)", description = "回滚文档到指定版本，支持数据库 ID 或版本号")
    @PreAuthorize("@permissionService.canAccessDocument(authentication.principal.id, #documentId) or hasRole('SUPER_ADMIN')")
    public ResponseEntity<Result<DocumentDetailResponse>> rollbackDocumentVersion(
            @PathVariable final Long documentId,
            @PathVariable final String versionId) {
        final Long currentUserId = currentUserId();
        
        String targetVersion = versionId;
        try {
            final Long vId = Long.parseLong(versionId);
            final DocumentVersion docVersion = documentVersionService.listVersions(documentId, currentUserId).stream()
                    .filter(v -> v.getId().equals(vId))
                    .findFirst()
                    .orElse(null);
            if (docVersion != null) {
                targetVersion = docVersion.getVersionNumber();
            }
        } catch (NumberFormatException e) {
            log.debug("版本ID非数字，按原始版本号处理: {}", versionId);
        }

        final Document restored = documentVersionService.rollbackToVersion(documentId, targetVersion, currentUserId);
        final DocumentDetailResponse response = DocumentDetailResponse.fromEntity(restored);
        return ResponseEntity.ok(Result.success(response));
    }


    @GetMapping("/documents/{documentId}/versions/diff")
    @Operation(summary = "比较文档版本差异", description = "比较两个文档版本的内容差异，返回逐行变更明细和汇总统计")
    @RequirePermission("document:view")
    @PreAuthorize("hasAuthority('document:view')")
    public Result<VersionDiffResponse> diffVersions(@PathVariable final Long documentId,
                                                     @RequestParam("from") final String fromVersion,
                                                     @RequestParam("to") final String toVersion) {
        log.info("比较文档版本差异请求, documentId={}, from={}, to={}", documentId, fromVersion, toVersion);

        final Long currentUserId = currentUserId();
        final VersionDiffResult diffResult = documentVersionService.compareVersions(documentId, fromVersion, toVersion, currentUserId);

        final List<VersionDiffResponse.DiffChange> changes = diffResult.getChanges().stream()
                .map(c -> VersionDiffResponse.DiffChange.builder()
                        .type(c.getType())
                        .lineNumber(c.getLineNumber())
                        .content(c.getContent())
                        .build())
                .collect(Collectors.toList());

        final VersionDiffResponse response = VersionDiffResponse.builder()
                .fromVersion(diffResult.getFromVersion())
                .toVersion(diffResult.getToVersion())
                .fromContent(diffResult.getFromContent())
                .toContent(diffResult.getToContent())
                .changes(changes)
                .summary(VersionDiffResponse.DiffSummary.builder()
                        .addedLines(diffResult.getSummary().getAddedLines())
                        .removedLines(diffResult.getSummary().getRemovedLines())
                        .modifiedLines(diffResult.getSummary().getModifiedLines())
                        .build())
                .build();

        return Result.success(response);
    }

    private Long currentUserId() {
        return SecurityUtils.getCurrentUserId()
                .orElseThrow(() -> new AuthenticationCredentialsNotFoundException("用户未登录"));
    }
}
