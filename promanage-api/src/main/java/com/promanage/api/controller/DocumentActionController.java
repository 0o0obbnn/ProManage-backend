package com.promanage.api.controller;

import com.promanage.api.dto.request.BatchIdRequest;
import com.promanage.api.dto.request.CreateDocumentFolderRequest;
import com.promanage.api.dto.request.CreateDocumentVersionRequest;
import com.promanage.api.dto.request.MoveDocumentRequest;
import com.promanage.api.dto.request.UpdateDocumentTagsRequest;
import com.promanage.api.dto.request.UpdateDocumentFolderRequest;
import com.promanage.api.dto.response.DocumentDetailResponse;
import com.promanage.api.dto.response.DocumentFolderResponse;
import com.promanage.api.dto.response.DocumentPreviewResponse;
import com.promanage.api.dto.response.DocumentResponse;
import com.promanage.api.dto.response.DocumentStatistics;
import com.promanage.api.dto.response.DocumentUserSummary;
import com.promanage.api.dto.response.DocumentVersionResponse;
import com.promanage.common.domain.Result;
import com.promanage.common.domain.ResultCode;
import com.promanage.common.entity.User;
import com.promanage.common.exception.BusinessException;
import com.promanage.common.result.PageResult;
import com.promanage.infrastructure.security.SecurityUtils;
import com.promanage.service.dto.request.AutosaveRequest;
import com.promanage.service.dto.request.CreateDocumentRequest;
import com.promanage.service.dto.request.DocumentUploadRequest;
import com.promanage.service.dto.request.UpdateDocumentRequest;
import com.promanage.service.entity.Document;
import com.promanage.service.entity.DocumentFolder;
import com.promanage.service.entity.DocumentVersion;
import com.promanage.service.IDocumentCommentService;
import com.promanage.service.IDocumentFolderService;
import com.promanage.service.IDocumentPreviewService;
import com.promanage.service.IDocumentService;
import com.promanage.service.IDocumentVersionService;
import com.promanage.service.IPermissionService;
import com.promanage.service.ITagService;
import com.promanage.service.IUserService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.util.StringUtils;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.AuthenticationCredentialsNotFoundException;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

@Slf4j
@RestController
@RequestMapping("/api/v1")
@Tag(name = "文档操作", description = "提供文档的创建、更新、删除、分享等操作接口")
@RequiredArgsConstructor
public class DocumentActionController {

    private static final String DOCUMENT_ENTITY_TYPE = "DOCUMENT";

    @Value("${promanage.upload.local-dir:./data/uploads}")
    private String localUploadDir;

    private final IDocumentService documentService;
    private final IDocumentPreviewService documentPreviewService;
    private final IDocumentVersionService documentVersionService;
    private final IDocumentFolderService documentFolderService;
    private final IUserService userService;
    private final ITagService tagService;
    private final IPermissionService permissionService;
    private final IDocumentCommentService documentCommentService;

    @PostMapping("/projects/{projectId}/documents")
    @Operation(summary = "创建文档", description = "在指定项目中创建新文档")
    @PreAuthorize("hasAuthority('document:create') and (@permissionService.isProjectMember(authentication.principal.id, #projectId) or hasRole('SUPER_ADMIN'))")
    public ResponseEntity<Result<DocumentDetailResponse>> createDocument(@PathVariable Long projectId,
                                                                         @Valid @RequestBody CreateDocumentRequest request) {
        log.info("创建文档请求, projectId={}, title={}", projectId, request.getTitle());

        Long currentUserId = currentUserId();
        ensureProjectConsistency(projectId, request.getProjectId());
        request.setProjectId(projectId);

        Document document = documentService.createDocument(projectId, request, currentUserId);
        DocumentDetailResponse response = DocumentDetailResponse.fromEntity(document);
        populateDetailResponse(response, document, currentUserId);

        log.info("文档创建成功, documentId={}", response.getId());
        return ResponseEntity.status(HttpStatus.CREATED).body(Result.success(response));
    }

    @PostMapping("/documents/batch-delete")
    @Operation(summary = "批量删除文档（兼容路径）")
    @PreAuthorize("hasAuthority('document:delete')")
    public Result<Map<String, Object>> batchDeleteDocuments(@RequestBody(required = false) BatchIdRequest request) {
        Long currentUserId = currentUserId();
        List<Long> ids = request != null && request.getIds() != null ? request.getIds() : List.of();
        // 逐文档权限校验（ADMIN 放行）
        if (!SecurityUtils.isAdmin()) {
            for (Long docId : ids) {
                if (!permissionService.canAccessDocument(currentUserId, docId)) {
                    throw new AccessDeniedException("无权操作文档: " + docId);
                }
            }
        }
        int affected = ids.isEmpty() ? 0 : documentService.batchDelete(ids, currentUserId);
        return Result.success(Map.of("success", true, "affectedCount", affected));
    }

    @PutMapping("/documents/{documentId}/tags")
    @Operation(summary = "更新文档标签（兼容路径）")
    @PreAuthorize("hasAuthority('document:update') and @permissionService.canAccessDocument(authentication.principal.id, #documentId) or hasRole('SUPER_ADMIN')")
    public Result<Map<String, Object>> updateDocumentTags(@PathVariable Long documentId,
                                                          @RequestBody(required = false) UpdateDocumentTagsRequest payload) {
        List<String> tags = payload != null && payload.getTags() != null ? payload.getTags() : List.of();
        UpdateDocumentRequest request = new UpdateDocumentRequest();
        request.setTags(tags);
        request.setChangelog("update tags");
        documentService.updateDocument(documentId, request, currentUserId());
        return Result.success(Map.of("id", documentId, "tags", tags));
    }

    @PostMapping("/documents/{documentId}/versions")
    @Operation(summary = "创建文档版本（兼容路径）")
    @PreAuthorize("hasAuthority('document:update') and @permissionService.canAccessDocument(authentication.principal.id, #documentId) or hasRole('SUPER_ADMIN')")
    public Result<Map<String, Object>> createDocumentVersion(@PathVariable Long documentId,
                                                             @RequestBody(required = false) CreateDocumentVersionRequest payload) {
        Long currentUserId = currentUserId();
        String changeLog = payload == null || payload.getChangeLog() == null ? "manual version checkpoint"
                : payload.getChangeLog();
        String version = documentVersionService.autoCreateVersion(documentId, changeLog, currentUserId);
        return Result.success(Map.of("documentId", documentId, "version", version));
    }

    @PostMapping(value = "/documents/{documentId}/versions", consumes = org.springframework.http.MediaType.MULTIPART_FORM_DATA_VALUE)
    @Operation(summary = "上传文档新版本")
    @PreAuthorize("hasAuthority('document:update') and @permissionService.canAccessDocument(authentication.principal.id, #documentId) or hasRole('SUPER_ADMIN')")
    public Result<DocumentVersionResponse> uploadVersion(
            @PathVariable Long documentId,
            @RequestParam("file") MultipartFile file,
            @RequestParam(value = "changes", required = false) String changes) throws IOException {
        Long currentUserId = currentUserId();
        DocumentVersion version = documentService.uploadVersion(documentId, file, changes, currentUserId);
        return Result.success(DocumentVersionResponse.fromEntityWithUser(version, userService));
    }

    @PutMapping("/documents/{documentId}/move")
    @Operation(summary = "移动文档（兼容路径）")
    @PreAuthorize("hasAuthority('document:update') and @permissionService.canAccessDocument(authentication.principal.id, #documentId) or hasRole('SUPER_ADMIN')")
    public Result<Map<String, Object>> moveDocument(@PathVariable Long documentId,
                                                    @RequestBody(required = false) MoveDocumentRequest payload) {
        Long currentUserId = currentUserId();
        Long folderId = payload == null ? null
                : (payload.getTargetFolderId() != null ? payload.getTargetFolderId() : payload.getFolderId());
        if (folderId == null) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "targetFolderId/folderId 不能为空");
        }

        // 校验目标文件夹所属项目的成员权限（ADMIN 由 PreAuthorize 放行）
        if (!SecurityUtils.isAdmin()) {
            DocumentFolder targetFolder = documentFolderService.getFolderById(folderId);
            Long targetProjectId = targetFolder != null ? targetFolder.getProjectId() : null;
            if (targetProjectId == null
                    || !permissionService.isProjectMember(currentUserId, targetProjectId)) {
                throw new AccessDeniedException("无权移动文档到目标文件夹: " + folderId);
            }
        }

        UpdateDocumentRequest request = new UpdateDocumentRequest();
        request.setFolderId(folderId);
        request.setChangelog("move document");
        documentService.updateDocument(documentId, request, currentUserId);
        return Result.success(Map.of("success", true, "documentId", documentId, "folderId", folderId));
    }

    @PostMapping("/documents/{documentId}/share")
    @Operation(summary = "分享文档（兼容路径）")
    @PreAuthorize("hasAuthority('document:update') and @permissionService.canAccessDocument(authentication.principal.id, #documentId) or hasRole('SUPER_ADMIN')")
    public Result<Map<String, Object>> shareDocument(@PathVariable Long documentId,
                                                     @RequestBody(required = false) Map<String, Object> payload) {
        // 动态载荷保留 Map：分享配置字段未固定，整体透传回响应，不做字段级校验
        Map<String, Object> share = payload == null ? Map.of() : payload;
        return Result.success(Map.of("success", true, "documentId", documentId, "share", share));
    }

    @PostMapping("/documents/{documentId}/copy")
    @Operation(summary = "复制文档（兼容路径）")
    @PreAuthorize("hasAuthority('document:create') and @permissionService.canAccessDocument(authentication.principal.id, #documentId) or hasRole('SUPER_ADMIN')")
    public Result<Map<String, Object>> copyDocument(@PathVariable Long documentId) {
        Long currentUserId = currentUserId();
        Document source = documentService.getById(documentId, currentUserId, true);

        CreateDocumentRequest request = new CreateDocumentRequest();
        request.setProjectId(source.getProjectId());
        request.setFolderId(source.getFolderId());
        request.setTitle(source.getTitle() + "-副本");
        request.setContent(source.getContent() == null ? "" : source.getContent());
        request.setContentType(source.getContentType());
        request.setSummary(source.getSummary());
        request.setType(source.getType());
        request.setPriority(source.getPriority());
        request.setIsTemplate(Boolean.TRUE.equals(source.getIsTemplate()));
        request.setTags(List.of());

        Document copied = documentService.createDocument(source.getProjectId(), request, currentUserId);
        return Result.success(Map.of("id", copied.getId(), "sourceId", documentId));
    }

    @GetMapping("/documents/{documentId}/preview")
    @Operation(summary = "获取文档预览", description = "将文档内容渲染为HTML预览，支持markdown、html、rich_text、text类型，二进制类型返回不支持标识")
    @PreAuthorize("hasAuthority('document:view') and @permissionService.canAccessDocument(authentication.principal.id, #documentId) or hasRole('SUPER_ADMIN')")
    public Result<DocumentPreviewResponse> previewDocument(@PathVariable Long documentId) {
        log.info("获取文档预览请求, documentId={}", documentId);

        Long currentUserId = currentUserId();
        Document document = documentService.getById(documentId, currentUserId, false);
        IDocumentPreviewService.PreviewResult previewResult = documentPreviewService.preview(document);

        DocumentPreviewResponse response = DocumentPreviewResponse.builder()
                .documentId(previewResult.documentId())
                .previewType(previewResult.previewType())
                .content(previewResult.content())
                .supported(previewResult.supported())
                .reason(previewResult.reason())
                .build();

        log.info("获取文档预览成功, documentId={}, supported={}", documentId, previewResult.supported());
        return Result.success(response);
    }

    @PostMapping("/projects/{projectId}/documents/upload")
    @Operation(summary = "上传文档文件", description = "上传文档文件并创建文档记录")
    @PreAuthorize("hasAuthority('document:create') and (@permissionService.isProjectMember(authentication.principal.id, #projectId) or hasRole('SUPER_ADMIN'))")
    public ResponseEntity<Result<DocumentDetailResponse>> uploadDocument(
            @PathVariable Long projectId,
            @RequestParam("file") MultipartFile file,
            @RequestParam(name = "title", required = false) String title,
            @RequestParam(name = "description", required = false) String description,
            @RequestParam(name = "folder_id", required = false) Long folderId
    ) throws java.io.IOException {
        Long currentUserId = currentUserId();
        DocumentUploadRequest request = new DocumentUploadRequest();
        request.setFile(file);
        request.setProjectId(projectId);
        request.setTitle(title);
        request.setDescription(description);
        request.setFolderId(folderId);
        Document document = documentService.upload(request, currentUserId);
        DocumentDetailResponse response = DocumentDetailResponse.fromEntity(document);
        populateDetailResponse(response, document, currentUserId);
        return ResponseEntity.status(HttpStatus.CREATED).body(Result.success(response));
    }

    @PostMapping("/documents/upload")
    @Operation(summary = "上传文档文件 (全局)", description = "上传文档文件并创建文档记录，支持从 Form 参数读取项目 ID")
    @PreAuthorize("hasAuthority('document:create') and isAuthenticated()")
    public ResponseEntity<Result<DocumentDetailResponse>> uploadDocumentGlobal(
            @RequestParam(name = "projectId", required = false) Long projectId,
            @RequestParam(name = "project_id", required = false) Long projectIdSnake,
            @RequestParam("file") MultipartFile file,
            @RequestParam(name = "title", required = false) String title,
            @RequestParam(name = "description", required = false) String description,
            @RequestParam(name = "folderId", required = false) Long folderId,
            @RequestParam(name = "folder_id", required = false) Long folderIdSnake
    ) throws java.io.IOException {
        Long finalProjectId = projectId != null ? projectId : projectIdSnake;
        Long finalFolderId = folderId != null ? folderId : folderIdSnake;
        
        if (finalProjectId == null) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "projectId is required");
        }
        
        Long currentUserId = currentUserId();
        if (!permissionService.isProjectMember(currentUserId, finalProjectId) && 
            !SecurityUtils.getCurrentUserRoles().contains("ADMIN") &&
            !SecurityUtils.getCurrentUserRoles().contains("ROLE_ADMIN")) {
            throw new BusinessException(ResultCode.FORBIDDEN, "没有权限在此项目上传文档");
        }
        
        DocumentUploadRequest request = new DocumentUploadRequest();
        request.setFile(file);
        request.setProjectId(finalProjectId);
        request.setTitle(title);
        request.setDescription(description);
        request.setFolderId(finalFolderId);
        
        Document document = documentService.upload(request, currentUserId);
        DocumentDetailResponse response = DocumentDetailResponse.fromEntity(document);
        populateDetailResponse(response, document, currentUserId);
        return ResponseEntity.status(HttpStatus.CREATED).body(Result.success(response));
    }

    @PutMapping("/documents/{documentId}")
    @Operation(summary = "更新文档", description = "更新指定文档的信息")
    @PreAuthorize("hasAuthority('document:update') and @permissionService.canAccessDocument(authentication.principal.id, #documentId) or hasRole('SUPER_ADMIN')")
    public ResponseEntity<Result<DocumentDetailResponse>> updateDocument(@PathVariable Long documentId,
                                                                         @Valid @RequestBody UpdateDocumentRequest request) {
        log.info("更新文档请求, documentId={}", documentId);

        Long currentUserId = currentUserId();
        Document document = documentService.updateDocument(documentId, request, currentUserId);
        DocumentDetailResponse response = DocumentDetailResponse.fromEntity(document);
        populateDetailResponse(response, document, currentUserId);

        log.info("文档更新成功, documentId={}", documentId);
        return ResponseEntity.ok(Result.success(response));
    }

    @PutMapping("/documents/{documentId}/autosave")
    @Operation(summary = "自动保存文档", description = "在线编辑时自动保存文档内容，不创建版本记录，不强制要求 changelog")
    @PreAuthorize("hasAuthority('document:update') and @permissionService.canAccessDocument(authentication.principal.id, #documentId) or hasRole('SUPER_ADMIN')")
    public ResponseEntity<Result<DocumentDetailResponse>> autosaveDocument(@PathVariable Long documentId,
                                                                           @Valid @RequestBody AutosaveRequest request) {
        log.info("自动保存文档请求, documentId={}", documentId);

        Long currentUserId = currentUserId();
        Document document = documentService.autosave(documentId, request, currentUserId);
        DocumentDetailResponse response = DocumentDetailResponse.fromEntity(document);
        populateDetailResponse(response, document, currentUserId);

        log.info("自动保存文档成功, documentId={}", documentId);
        return ResponseEntity.ok(Result.success(response));
    }

    @DeleteMapping("/documents/{documentId}")
    @Operation(summary = "删除文档", description = "删除指定文档")
    @PreAuthorize("hasAuthority('document:delete') and @permissionService.canAccessDocument(authentication.principal.id, #documentId) or hasRole('SUPER_ADMIN')")
    public ResponseEntity<Void> deleteDocument(@PathVariable Long documentId) {
        log.info("删除文档请求, documentId={}", documentId);

        Long currentUserId = currentUserId();
        documentService.deleteDocument(documentId, currentUserId);

        log.info("文档删除成功, documentId={}", documentId);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/documents/folders")
    @Operation(summary = "创建文档文件夹", description = "创建新的文档文件夹")
    @PreAuthorize("hasAuthority('document:create') and (@permissionService.isProjectMember(authentication.principal.id, #request.projectId) or hasRole('SUPER_ADMIN'))")
    public Result<DocumentFolderResponse> createDocumentFolder(
            @Valid @RequestBody CreateDocumentFolderRequest request) {

        log.info("创建文档文件夹请求, name={}, projectId={}", request.getName(), request.getProjectId());

        Long currentUserId = currentUserId();
        DocumentFolder folder = new DocumentFolder();
        folder.setName(request.getName());
        folder.setDescription(request.getDescription());
        folder.setProjectId(request.getProjectId());
        folder.setParentId(request.getParentId() != null ? request.getParentId() : 0L);
        folder.setSortOrder(request.getSortOrder());
        folder.setCreatorId(currentUserId);

        Long folderId = documentFolderService.createFolder(folder);
        DocumentFolder createdFolder = documentFolderService.getFolderById(folderId);
        DocumentFolderResponse response = DocumentFolderResponse.fromEntity(createdFolder);

        log.info("文档文件夹创建成功, folderId={}", folderId);
        return Result.success(response);
    }

    @PutMapping("/documents/folders/{folderId}")
    @Operation(summary = "更新文档文件夹", description = "更新指定文档文件夹的信息")
    @PreAuthorize("hasAuthority('document:update') and isAuthenticated()")
    public Result<DocumentFolderResponse> updateDocumentFolder(@PathVariable Long folderId,
                                                               @Valid @RequestBody UpdateDocumentFolderRequest request) {
        log.info("更新文档文件夹请求, folderId={}", folderId);

        Long currentUserId = currentUserId();
        DocumentFolder existingFolder = documentFolderService.getFolderById(folderId);
        if (existingFolder == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "文件夹不存在");
        }

        if (!SecurityUtils.isAdmin() && !permissionService.isProjectMember(currentUserId, existingFolder.getProjectId())) {
            throw new BusinessException(ResultCode.FORBIDDEN, "无权修改此项目的文件夹");
        }

        DocumentFolder folder = new DocumentFolder();
        folder.setName(request.getName());
        folder.setDescription(request.getDescription());
        folder.setProjectId(request.getProjectId());
        folder.setParentId(request.getParentId());
        folder.setSortOrder(request.getSortOrder());
        folder.setUpdaterId(currentUserId);

        documentFolderService.updateFolder(folderId, folder);
        DocumentFolder updatedFolder = documentFolderService.getFolderById(folderId);
        DocumentFolderResponse response = DocumentFolderResponse.fromEntity(updatedFolder);

        log.info("文档文件夹更新成功, folderId={}", folderId);
        return Result.success(response);
    }

    @DeleteMapping("/documents/folders/{folderId}")
    @Operation(summary = "删除文档文件夹", description = "删除指定文档文件夹")
    @PreAuthorize("hasAuthority('document:delete') and isAuthenticated()")
    public Result<Void> deleteDocumentFolder(@PathVariable Long folderId) {
        log.info("删除文档文件夹请求, folderId={}", folderId);

        Long currentUserId = currentUserId();
        DocumentFolder existingFolder = documentFolderService.getFolderById(folderId);
        if (existingFolder != null) {
            if (!SecurityUtils.isAdmin() && !permissionService.isProjectMember(currentUserId, existingFolder.getProjectId())) {
                throw new BusinessException(ResultCode.FORBIDDEN, "无权删除此项目的文件夹");
            }
        }

        documentFolderService.deleteFolder(folderId);

        log.info("文档文件夹删除成功, folderId={}", folderId);
        return Result.success();
    }

    private Long currentUserId() {
        return SecurityUtils.getCurrentUserId()
                .orElseThrow(() -> new AuthenticationCredentialsNotFoundException("用户未登录"));
    }

    private List<Long> readIdList(Map<String, Object> payload, String key) {
        if (payload == null || !(payload.get(key) instanceof List<?> list)) {
            return List.of();
        }
        List<Long> ids = new ArrayList<>();
        for (Object value : list) {
            Long id = readLong(Map.of("v", value), "v");
            if (id != null) {
                ids.add(id);
            }
        }
        return ids;
    }

    private List<String> readStringList(Map<String, Object> payload, String key) {
        if (payload == null || !(payload.get(key) instanceof List<?> list)) {
            return List.of();
        }
        List<String> result = new ArrayList<>();
        for (Object value : list) {
            if (value != null) {
                String text = String.valueOf(value).trim();
                if (!text.isBlank()) {
                    result.add(text);
                }
            }
        }
        return result;
    }

    private Long readLong(Map<String, Object> payload, String key) {
        if (payload == null || payload.get(key) == null) {
            return null;
        }
        Object value = payload.get(key);
        if (value instanceof Number number) {
            return number.longValue();
        }
        try {
            return Long.parseLong(String.valueOf(value));
        } catch (NumberFormatException ex) {
            return null;
        }
    }

    @SafeVarargs
    private static <T> T firstNonNullLong(T... values) {
        for (T value : values) {
            if (value != null) {
                return value;
            }
        }
        return null;
    }

    private void ensureProjectConsistency(Long pathProjectId, Long bodyProjectId) {
        if (bodyProjectId != null && !Objects.equals(pathProjectId, bodyProjectId)) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "路径项目ID与请求体不一致");
        }
    }

    private void populateDocumentResponses(List<DocumentResponse> responses, Long currentUserId) {
        if (responses == null || responses.isEmpty()) {
            return;
        }

        Set<Long> userIds = new HashSet<>();
        Set<Long> projectIds = new HashSet<>();
        Set<Long> folderIds = new HashSet<>();

        for (DocumentResponse response : responses) {
            if (response.getCreatorId() != null) {
                userIds.add(response.getCreatorId());
            }
            if (response.getReviewerId() != null) {
                userIds.add(response.getReviewerId());
            }
            if (response.getUpdaterId() != null) {
                userIds.add(response.getUpdaterId());
            }
            if (response.getProjectId() != null) {
                projectIds.add(response.getProjectId());
            }
            if (response.getFolderId() != null && response.getFolderId() > 0) {
                folderIds.add(response.getFolderId());
            }
        }

        Map<Long, User> userMap = userIds.isEmpty()
                ? Collections.emptyMap()
                : userService.getByIds(new ArrayList<>(userIds));

        Map<Long, String> projectNameMap = projectIds.isEmpty()
                ? Collections.emptyMap()
                : documentService.getProjectNames(new ArrayList<>(projectIds), currentUserId);

        Map<Long, String> folderNameMap = folderIds.isEmpty()
                ? Collections.emptyMap()
                : documentFolderService.getFolderNamesByIds(new ArrayList<>(folderIds));

        for (DocumentResponse response : responses) {
            if (response.getCreatorId() != null) {
                User creator = userMap.get(response.getCreatorId());
                if (creator != null) {
                    String creatorDisplayName = creator.getRealName();
                    if (creatorDisplayName == null || creatorDisplayName.isBlank()) {
                        creatorDisplayName = creator.getUsername();
                    }
                    response.setCreatorName(creatorDisplayName);
                    response.setCreatorAvatar(creator.getAvatar());
                    response.setAuthor(DocumentUserSummary.builder()
                            .id(creator.getId())
                            .username(creator.getUsername())
                            .displayName(creatorDisplayName)
                            .avatar(creator.getAvatar())
                            .build());
                }
            }

            if (response.getReviewerId() != null) {
                User reviewer = userMap.get(response.getReviewerId());
                if (reviewer != null) {
                    String reviewerDisplayName = reviewer.getRealName();
                    if (reviewerDisplayName == null || reviewerDisplayName.isBlank()) {
                        reviewerDisplayName = reviewer.getUsername();
                    }
                    response.setReviewer(DocumentUserSummary.builder()
                            .id(reviewer.getId())
                            .username(reviewer.getUsername())
                            .displayName(reviewerDisplayName)
                            .avatar(reviewer.getAvatar())
                            .build());
                }
            }

            if (response.getUpdaterId() != null) {
                User updater = userMap.get(response.getUpdaterId());
                if (updater != null) {
                    String updaterDisplayName = updater.getRealName();
                    if (updaterDisplayName == null || updaterDisplayName.isBlank()) {
                        updaterDisplayName = updater.getUsername();
                    }
                    response.setUpdaterName(updaterDisplayName);
                }
            }

            if (response.getProjectId() != null) {
                response.setProjectName(projectNameMap.get(response.getProjectId()));
            }

            if (response.getFolderId() != null && response.getFolderId() > 0) {
                response.setFolderName(folderNameMap.get(response.getFolderId()));
            }
        }
    }

    private void populateDetailResponse(DocumentDetailResponse response, Document document, Long currentUserId) {
        if (response == null || document == null) {
            return;
        }

        populateDocumentResponses(Collections.singletonList(response), currentUserId);

        try {
            List<DocumentVersion> versions = documentVersionService.listVersions(document.getId(), currentUserId);
            if (versions != null && !versions.isEmpty()) {
                Set<Long> versionCreatorIds = versions.stream()
                        .map(DocumentVersion::getCreatorId)
                        .filter(Objects::nonNull)
                        .collect(Collectors.toSet());

                Map<Long, User> versionCreators = versionCreatorIds.isEmpty()
                        ? Collections.emptyMap()
                        : userService.getByIds(new ArrayList<>(versionCreatorIds));

                List<DocumentVersionResponse> versionResponses = versions.stream()
                        .map(version -> {
                            User creator = versionCreators.get(version.getCreatorId());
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

                response.setVersions(versionResponses);
                response.setVersionsCount(versionResponses.size());
            } else {
                response.setVersions(Collections.emptyList());
                response.setVersionsCount(0);
            }
        } catch (Exception ex) {
            log.warn("获取文档版本历史失败, documentId={}", document.getId(), ex);
            response.setVersions(Collections.emptyList());
            response.setVersionsCount(0);
        }

        try {
            int weeklyViews = documentService.getWeeklyViewCount(document.getId(), currentUserId);
            int favoriteCount = documentService.getFavoriteCount(document.getId(), currentUserId);
            int commentCount = documentCommentService.countByDocumentId(document.getId());
            int totalViews = document.getViewCount() != null ? document.getViewCount() : 0;

            DocumentStatistics statistics = DocumentStatistics.builder()
                    .totalVersions(response.getVersionsCount())
                    .totalViews(totalViews)
                    .weekViews(weeklyViews)
                    .favoriteCount(favoriteCount)
                    .commentCount(commentCount)
                    .build();

            response.setStatistics(statistics);
            response.setLikeCount(favoriteCount);
            response.setCommentsCount(commentCount);
        } catch (Exception ex) {
            log.warn("构建文档统计信息失败, documentId={}", document.getId(), ex);
        }

        try {
            List<String> tagNames = tagService.getTagsByDocumentId(document.getId()).stream()
                    .map(com.promanage.service.entity.Tag::getName)
                    .filter(Objects::nonNull)
                    .map(String::trim)
                    .filter(name -> !name.isEmpty())
                    .collect(Collectors.toList());
            response.setTags(tagNames);
        } catch (Exception ex) {
            log.warn("加载文档标签失败, documentId={}", document.getId(), ex);
        }

        if (response.getAttachments() == null) {
            response.setAttachments(Collections.emptyList());
        }

        if (response.getRelations() == null) {
            response.setRelations(Collections.emptyList());
        }
    }

    /**
     * Serve locally-stored document files (used when MinIO is disabled).
     * Requires authentication — the frontend sends the JWT token in the Authorization header.
     */
    @GetMapping("/documents/files/{filename:.+}")
    @Operation(summary = "获取文档文件", description = "流式传输本地存储的文档文件")
    @PreAuthorize("hasAuthority('document:view') and isAuthenticated()")
    public void serveLocalFile(@PathVariable String filename, HttpServletResponse response) throws IOException {
        // Prevent path traversal
        String sanitized = Paths.get(filename).getFileName().toString();
        if (!StringUtils.hasText(sanitized)) {
            response.sendError(HttpServletResponse.SC_BAD_REQUEST, "无效的文件名");
            return;
        }

        Path filePath = Paths.get(localUploadDir).resolve(sanitized).normalize();
        Path uploadRoot = Paths.get(localUploadDir).normalize().toAbsolutePath();

        // Security: ensure the resolved path is within the upload directory
        if (!filePath.toAbsolutePath().startsWith(uploadRoot)) {
            log.warn("路径遍历攻击尝试, filename={}", filename);
            response.sendError(HttpServletResponse.SC_FORBIDDEN, "访问被拒绝");
            return;
        }

        if (!Files.exists(filePath) || !Files.isReadable(filePath)) {
            log.warn("请求的文件不存在或不可读, path={}", filePath);
            response.sendError(HttpServletResponse.SC_NOT_FOUND, "文件不存在");
            return;
        }

        String contentType = Files.probeContentType(filePath);
        if (contentType == null) {
            contentType = "application/octet-stream";
        }
        response.setContentType(contentType);
        response.setContentLengthLong(Files.size(filePath));
        String encodedName = URLEncoder.encode(sanitized, StandardCharsets.UTF_8).replace("+", "%20");
        response.setHeader("Content-Disposition", "inline; filename*=UTF-8''" + encodedName);
        response.setHeader("Cache-Control", "private, max-age=3600");

        try (InputStream in = Files.newInputStream(filePath);
             OutputStream out = response.getOutputStream()) {
            byte[] buffer = new byte[8192];
            int read;
            while ((read = in.read(buffer)) != -1) {
                out.write(buffer, 0, read);
            }
        }
        log.debug("文件服务成功, filename={}", sanitized);
    }
}
