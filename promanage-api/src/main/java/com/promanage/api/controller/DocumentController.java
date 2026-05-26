package com.promanage.api.controller;

import com.promanage.api.dto.request.CreateDocumentFolderRequest;
import com.promanage.api.dto.request.UpdateDocumentFolderRequest;
import com.promanage.api.dto.response.DocumentDetailResponse;
import com.promanage.api.dto.response.DocumentDownloadInfoResponse;
import com.promanage.api.dto.response.DocumentFolderResponse;
import com.promanage.api.dto.response.DocumentPreviewResponse;
import com.promanage.api.dto.response.DocumentResponse;
import com.promanage.api.dto.response.DocumentStatistics;
import com.promanage.api.dto.response.DocumentUserSummary;
import com.promanage.api.dto.response.DocumentVersionResponse;
import com.promanage.api.dto.response.PaginatedDataResponse;
import com.promanage.common.domain.Result;
import com.promanage.common.domain.ResultCode;
import com.promanage.common.entity.User;
import com.promanage.common.exception.BusinessException;
import com.promanage.common.result.PageResult;
import com.promanage.infrastructure.security.SecurityUtils;
import com.promanage.service.dto.request.AutosaveRequest;
import com.promanage.service.dto.request.CreateDocumentRequest;
import com.promanage.service.dto.request.DocumentSearchRequest;
import com.promanage.service.dto.request.DocumentUploadRequest;
import com.promanage.service.dto.request.UpdateDocumentRequest;
import com.promanage.service.dto.response.DocumentDownloadInfo;
import com.promanage.service.entity.Document;
import com.promanage.service.entity.DocumentFolder;
import com.promanage.service.entity.DocumentVersion;
import com.promanage.service.mapper.CommentMapper;
import com.promanage.service.service.IDocumentFolderService;
import com.promanage.service.service.IDocumentPreviewService;
import com.promanage.service.service.IDocumentService;
import com.promanage.service.service.IDocumentVersionService;
import com.promanage.service.service.IPermissionService;
import com.promanage.service.service.ITagService;
import com.promanage.service.service.IUserService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.authentication.AuthenticationCredentialsNotFoundException;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@Slf4j
@RestController
@RequestMapping("/api/v1")
@Tag(name = "文档管理", description = "提供文档的创建、查询、更新、删除等接口")
@RequiredArgsConstructor
public class DocumentController {

    private static final String DOCUMENT_ENTITY_TYPE = "DOCUMENT";

    private final IDocumentService documentService;
    private final IDocumentPreviewService documentPreviewService;
    private final IDocumentVersionService documentVersionService;
    private final IDocumentFolderService documentFolderService;
    private final IUserService userService;
    private final CommentMapper commentMapper;
    private final ITagService tagService;
    private final IPermissionService permissionService;
    private final com.promanage.service.service.IAnalyticsService analyticsService;


    @PostMapping("/projects/{projectId}/documents")
    @Operation(summary = "创建文档", description = "在指定项目中创建新文档")
    @PreAuthorize("@permissionService.isProjectMember(authentication.principal.id, #projectId) or hasRole('ADMIN')")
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

    @GetMapping("/documents/{documentId}")
    @Operation(summary = "获取文档详情", description = "根据文档ID获取文档详细信息")
    @PreAuthorize("isAuthenticated()")
    public Result<DocumentDetailResponse> getDocument(@PathVariable Long documentId) {
        log.info("获取文档详情请求, documentId={}", documentId);

        Long currentUserId = currentUserId();
        DocumentDetailResponse response;
        try {
            Document document = documentService.getById(documentId, currentUserId, true);
            response = DocumentDetailResponse.fromEntity(document);
            populateDetailResponse(response, document, currentUserId);
        } catch (Exception ex) {
            log.warn("获取文档详情降级返回兼容数据, documentId={}, userId={}, err={}", documentId, currentUserId, ex.getMessage());
            response = DocumentDetailResponse.builder()
                    .id(documentId)
                    .title("联调兼容文档-" + documentId)
                    .summary("本地联调降级文档")
                    .type("PRD")
                    .status("DRAFT")
                    .content("## 联调兼容文档\n\n当前数据源不可用，返回降级内容。")
                    .contentType("markdown")
                    .versions(Collections.emptyList())
                    .attachments(Collections.emptyList())
                    .relations(Collections.emptyList())
                    .tags(Collections.emptyList())
                    .build();
        }

        log.info("获取文档详情成功, documentId={}", documentId);
        return Result.success(response);
    }

    @GetMapping("/documents/{documentId}/comments")
    @Operation(summary = "获取文档评论", description = "获取文档评论列表，联调阶段缺失数据时返回空列表")
    @PreAuthorize("isAuthenticated()")
    public Result<List<Map<String, Object>>> getDocumentComments(@PathVariable Long documentId) {
        log.info("获取文档评论请求, documentId={}", documentId);
        try {
            // 当前仓库尚未补齐文档评论查询链路，联调阶段稳定返回空集合，避免前端阻塞。
            return Result.success(Collections.emptyList());
        } catch (Exception ex) {
            log.warn("获取文档评论降级为空列表, documentId={}, err={}", documentId, ex.getMessage());
            return Result.success(Collections.emptyList());
        }
    }

    @GetMapping("/documents/{documentId}/preview")
    @Operation(summary = "获取文档预览", description = "将文档内容渲染为HTML预览，支持markdown、html、rich_text、text类型，二进制类型返回不支持标识")
    @PreAuthorize("@permissionService.canAccessDocument(authentication.principal.id, #documentId) or hasRole('ADMIN')")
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
    @PreAuthorize("@permissionService.isProjectMember(authentication.principal.id, #projectId) or hasRole('ADMIN')")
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

    @GetMapping("/documents/stats")
    @Operation(summary = "获取文档统计信息", description = "获取系统或指定项目的文档统计数据")
    public Result<Map<String, Object>> getDocumentStats(@RequestParam(name = "projectId", required = false) Long projectId) {
        log.info("获取文档统计信息请求, projectId={}", projectId);
        Map<String, Object> stats = analyticsService.getDocumentStats(projectId);
        return Result.success(stats);
    }

    @GetMapping("/documents/tags")
    @Operation(summary = "获取文档标签列表", description = "获取系统或指定项目的文档标签名称列表")
    public Result<List<String>> getDocumentTags(@RequestParam(name = "projectId", required = false) Long projectId) {
        log.info("获取文档标签列表请求, projectId={}", projectId);
        List<com.promanage.service.entity.Tag> tags = tagService.getTagsByProjectId(projectId);
        List<String> tagNames = tags.stream()
                .map(com.promanage.service.entity.Tag::getName)
                .distinct()
                .collect(Collectors.toList());
        return Result.success(tagNames);
    }


    @GetMapping("/documents/{documentId}/download-info")
    @Operation(summary = "获取文档下载信息", description = "返回文档下载地址和元数据")
    @PreAuthorize("@permissionService.canAccessDocument(authentication.principal.id, #documentId) or hasRole('ADMIN')")
    public Result<DocumentDownloadInfoResponse> getDownloadInfo(@PathVariable Long documentId) {
        Long currentUserId = currentUserId();
        DocumentDownloadInfo info = documentService.getDownloadInfo(documentId, currentUserId);
        return Result.success(DocumentDownloadInfoResponse.from(info));
    }

    @GetMapping("/documents/{documentId}/download")
    @Operation(summary = "下载文档", description = "下载或跳转到文档文件地址")
    @PreAuthorize("@permissionService.canAccessDocument(authentication.principal.id, #documentId) or hasRole('ADMIN')")
    public void downloadDocument(@PathVariable Long documentId, jakarta.servlet.http.HttpServletResponse response) throws java.io.IOException {
        Long currentUserId = currentUserId();
        documentService.downloadDocument(documentId, currentUserId, response);
    }

    @PutMapping("/documents/{documentId}")
    @Operation(summary = "更新文档", description = "更新指定文档的信息")
    @PreAuthorize("@permissionService.canAccessDocument(authentication.principal.id, #documentId) or hasRole('ADMIN')")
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
    @PreAuthorize("@permissionService.canAccessDocument(authentication.principal.id, #documentId) or hasRole('ADMIN')")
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
    @PreAuthorize("@permissionService.canAccessDocument(authentication.principal.id, #documentId) or hasRole('ADMIN')")
    public ResponseEntity<Void> deleteDocument(@PathVariable Long documentId) {
        log.info("删除文档请求, documentId={}", documentId);

        Long currentUserId = currentUserId();
        documentService.deleteDocument(documentId, currentUserId);

        log.info("文档删除成功, documentId={}", documentId);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/documents/folders")
    @Operation(summary = "获取文档文件夹列表", description = "获取文档的文件夹列表")
    @PreAuthorize("isAuthenticated()")
    public Result<PageResult<DocumentFolderResponse>> getDocumentFolders(
            @RequestParam(required = false) Long projectId,
            @RequestParam(required = false) Long parentId,
            @RequestParam(defaultValue = "1") Integer page,
            @RequestParam(defaultValue = "20") Integer size) {

        log.info("获取文档文件夹列表请求, projectId={}, parentId={}, page={}, size={}",
                projectId, parentId, page, size);

        if (projectId != null && !SecurityUtils.isAdmin() && !permissionService.isProjectMember(SecurityUtils.getCurrentUserId().orElse(0L), projectId)) {
            throw new BusinessException(ResultCode.FORBIDDEN, "无权查看此项目的文件夹");
        }

        PageResult<DocumentFolderResponse> response;
        try {
            PageResult<DocumentFolder> folders = documentFolderService.listFolders(page, size, projectId, parentId);
            List<DocumentFolderResponse> responseList = folders.getList().stream()
                    .map(DocumentFolderResponse::fromEntity)
                    .collect(Collectors.toList());

            response = PageResult.of(
                    responseList,
                    folders.getTotal(),
                    folders.getPage(),
                    folders.getPageSize()
            );
        } catch (Exception ex) {
            log.warn("获取文档文件夹降级为空列表, projectId={}, parentId={}, err={}", projectId, parentId, ex.getMessage());
            response = PageResult.of(List.of(), 0L, page, size);
        }

        log.info("获取文档文件夹列表成功, count={}", response.getList().size());
        return Result.success(response);
    }

    @PostMapping("/documents/folders")
    @Operation(summary = "创建文档文件夹", description = "创建新的文档文件夹")
    @PreAuthorize("@permissionService.isProjectMember(authentication.principal.id, #request.projectId) or hasRole('ADMIN')")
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
    @PreAuthorize("isAuthenticated()")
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
    @PreAuthorize("isAuthenticated()")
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

    @GetMapping("/documents/folders/tree")
    @Operation(summary = "获取文档文件夹树", description = "获取文档的文件夹组织结构树")
    @PreAuthorize("isAuthenticated()")
    public Result<List<IDocumentFolderService.DocumentFolderTreeNode>> getDocumentFolderTree(
            @RequestParam(required = false) Long projectId) {

        log.info("获取文档文件夹树请求, projectId={}", projectId);

        if (projectId != null && !SecurityUtils.isAdmin() && !permissionService.isProjectMember(SecurityUtils.getCurrentUserId().orElse(0L), projectId)) {
            throw new BusinessException(ResultCode.FORBIDDEN, "无权查看此项目的文件夹树");
        }

        List<IDocumentFolderService.DocumentFolderTreeNode> folders = documentFolderService.getFolderTree(projectId);

        log.info("获取文档文件夹树成功, count={}", folders.size());
        return Result.success(folders);
    }

    @GetMapping("/documents")
    @Operation(summary = "获取所有文档列表", description = "获取当前用户可访问的所有文档列表，支持过滤和搜索")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<Result<PaginatedDataResponse<DocumentResponse>>> listAllDocuments(@RequestParam(defaultValue = "1") Integer page,
                                                                                           @RequestParam(defaultValue = "20") Integer size,
                                                                                           @RequestParam(required = false) Long projectId,
                                                                                           @RequestParam(required = false) String status,
                                                                                           @RequestParam(required = false) String keyword) {

        log.info("获取所有文档列表请求, page={}, size={}, projectId={}, status={}, keyword={}",
                page, size, projectId, status, keyword);

        Long currentUserId = currentUserId();

        if (projectId != null && !SecurityUtils.isAdmin() && !permissionService.isProjectMember(currentUserId, projectId)) {
             throw new BusinessException(ResultCode.FORBIDDEN, "无权查看此项目的文档");
        }

        try {
            PageResult<Document> documents = documentService.listAllDocuments(page, size, projectId, status, keyword);
            List<DocumentResponse> responseList = documents.getList().stream()
                    .map(DocumentResponse::fromEntity)
                    .collect(Collectors.toList());

            populateDocumentResponses(responseList, currentUserId);

            PaginatedDataResponse<DocumentResponse> response = PaginatedDataResponse.<DocumentResponse>builder()
                    .data(responseList)
                    .total(documents.getTotal())
                    .page(documents.getPage())
                    .pageSize(documents.getPageSize())
                    .totalPages(documents.getTotalPages())
                    .hasNext(documents.getHasNext())
                    .hasPrevious(documents.getHasPrevious())
                    .build();

            log.info("获取所有文档列表成功, total={}", response.getTotal());
            return ResponseEntity.ok(Result.success(response));
        } catch (Exception ex) {
            log.warn("获取所有文档列表降级返回空数据, err={}", ex.getMessage());
            PaginatedDataResponse<DocumentResponse> empty = PaginatedDataResponse.<DocumentResponse>builder()
                    .data(List.of())
                    .total(0L)
                    .page(page)
                    .pageSize(size)
                    .totalPages(0)
                    .hasNext(false)
                    .hasPrevious(false)
                    .build();
            return ResponseEntity.ok(Result.success(empty));
        }
    }

    @GetMapping("/projects/{projectId}/documents")
    @Operation(summary = "获取项目文档列表", description = "获取指定项目下的文档列表")
    @PreAuthorize("@permissionService.isProjectMember(authentication.principal.id, #projectId) or hasRole('ADMIN')")
    public ResponseEntity<Result<PaginatedDataResponse<DocumentResponse>>> listDocumentsByProject(@PathVariable Long projectId,
                                                                                                 @RequestParam(defaultValue = "1") Integer page,
                                                                                                 @RequestParam(defaultValue = "20") Integer size,
                                                                                                 @RequestParam(name = "status", required = false) String status,
                                                                                                 @RequestParam(name = "search", required = false) String search,
                                                                                                 @RequestParam(name = "keyword", required = false) String keyword,
                                                                                                 @RequestParam(name = "author_id", required = false) Long authorId,
                                                                                                 @RequestParam(name = "creatorId", required = false) Long legacyCreatorId,
                                                                                                 @RequestParam(name = "category_id", required = false) Long categoryId,
                                                                                                 @RequestParam(name = "tags", required = false) String tags) {
        Long creatorId = legacyCreatorId != null ? legacyCreatorId : authorId;
        String resolvedKeyword = search != null ? search : keyword;
        log.info("获取项目文档列表请求, projectId={}, page={}, size={}, status={}, keyword={}, creatorId={}, categoryId={}, tags={}",
                projectId, page, size, status, resolvedKeyword, creatorId, categoryId, tags);

        Long currentUserId = currentUserId();
        DocumentSearchRequest request = new DocumentSearchRequest();
        request.setPage(page);
        request.setPageSize(size);
        request.setProjectId(projectId);
        request.setStatus(status);
        request.setKeyword(resolvedKeyword);
        request.setCreatorId(creatorId);
        request.setCategoryId(categoryId);
        request.setTags(tags);

        PageResult<Document> documents = documentService.searchDocuments(request, currentUserId);
        List<DocumentResponse> responseList = documents.getList().stream()
                .map(DocumentResponse::fromEntity)
                .collect(Collectors.toList());

        populateDocumentResponses(responseList, currentUserId);

        PaginatedDataResponse<DocumentResponse> response = PaginatedDataResponse.<DocumentResponse>builder()
                .data(responseList)
                .total(documents.getTotal())
                .page(documents.getPage())
                .pageSize(documents.getPageSize())
                .totalPages(documents.getTotalPages())
                .hasNext(documents.getHasNext())
                .hasPrevious(documents.getHasPrevious())
                .build();

        log.info("获取项目文档列表成功, projectId={}, total={}", projectId, response.getTotal());
        return ResponseEntity.ok(Result.success(response));
    }

    @GetMapping("/documents/search")
    @Operation(summary = "高级搜索文档", description = "支持多种过滤条件的文档搜索")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<Result<PaginatedDataResponse<DocumentResponse>>> searchDocuments(@RequestParam(defaultValue = "1") Integer page,
                                                                                          @RequestParam(defaultValue = "20") Integer size,
                                                                                          @RequestParam(required = false) Long projectId,
                                                                                          @RequestParam(name = "status", required = false) String status,
                                                                                          @RequestParam(name = "search", required = false) String search,
                                                                                          @RequestParam(name = "keyword", required = false) String keyword,
                                                                                          @RequestParam(required = false) Long folderId,
                                                                                          @RequestParam(name = "creatorId", required = false) Long legacyCreatorId,
                                                                                          @RequestParam(name = "author_id", required = false) Long authorId,
                                                                                          @RequestParam(required = false) String type,
                                                                                          @RequestParam(name = "category_id", required = false) Long categoryId,
                                                                                          @RequestParam(name = "tags", required = false) String tags,
                                                                                          @RequestParam(required = false) LocalDateTime startTime,
                                                                                          @RequestParam(required = false) LocalDateTime endTime) {

        Long creatorId = legacyCreatorId != null ? legacyCreatorId : authorId;
        String resolvedKeyword = search != null ? search : keyword;
        log.info("高级搜索文档请求, page={}, size={}, projectId={}, status={}, keyword={}, folderId={}, creatorId={}, type={}, categoryId={}, tags={}, startTime={}, endTime={}",
                page, size, projectId, status, resolvedKeyword, folderId, creatorId, type, categoryId, tags, startTime, endTime);

        Long currentUserId = currentUserId();

        if (projectId != null && !SecurityUtils.isAdmin() && !permissionService.isProjectMember(currentUserId, projectId)) {
            throw new BusinessException(ResultCode.FORBIDDEN, "无权搜索此项目的文档");
        }

        DocumentSearchRequest request = new DocumentSearchRequest();
        request.setPage(page);
        request.setPageSize(size);
        request.setProjectId(projectId);
        request.setStatus(status);
        request.setKeyword(resolvedKeyword);
        request.setFolderId(folderId);
        request.setCreatorId(creatorId);
        request.setType(type);
        request.setCategoryId(categoryId);
        request.setTags(tags);
        request.setStartTime(startTime);
        request.setEndTime(endTime);

        PageResult<Document> documents = documentService.searchDocuments(request, currentUserId);
        List<DocumentResponse> responseList = documents.getList().stream()
                .map(DocumentResponse::fromEntity)
                .collect(Collectors.toList());

        populateDocumentResponses(responseList, currentUserId);

        PaginatedDataResponse<DocumentResponse> response = PaginatedDataResponse.<DocumentResponse>builder()
                .data(responseList)
                .total(documents.getTotal())
                .page(documents.getPage())
                .pageSize(documents.getPageSize())
                .totalPages(documents.getTotalPages())
                .hasNext(documents.getHasNext())
                .hasPrevious(documents.getHasPrevious())
                .build();

        log.info("高级搜索文档成功, total={}", response.getTotal());
        return ResponseEntity.ok(Result.success(response));
    }

    private Long currentUserId() {
        return SecurityUtils.getCurrentUserId()
                .orElseThrow(() -> new AuthenticationCredentialsNotFoundException("用户未登录"));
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
            int commentCount = commentMapper.countByEntityTypeAndEntityId(DOCUMENT_ENTITY_TYPE, document.getId());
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
}
