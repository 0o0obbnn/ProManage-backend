package com.promanage.service.impl;

import java.util.Locale;
import com.promanage.common.config.UploadProperties;
import com.promanage.common.domain.ResultCode;
import com.promanage.common.enums.DocumentStatus;
import com.promanage.common.exception.BusinessException;
import com.promanage.common.result.PageResult;
import com.promanage.infrastructure.security.SecurityUtils;
import com.promanage.service.IProjectService;
import com.promanage.service.dto.request.AutosaveRequest;
import com.promanage.service.dto.request.CreateDocumentRequest;
import com.promanage.service.dto.request.DocumentSearchRequest;
import com.promanage.service.dto.request.DocumentUploadRequest;
import com.promanage.service.dto.request.UpdateDocumentRequest;
import com.promanage.service.dto.response.DocumentDownloadInfo;
import com.promanage.service.entity.Document;
import com.promanage.service.entity.DocumentVersion;
import com.promanage.service.entity.Project;
import com.promanage.infrastructure.minio.MinioService;
import com.promanage.service.mapper.DocumentMapper;
import com.promanage.service.IDocumentAccessLogService;
import com.promanage.service.IDocumentFavoriteService;
import com.promanage.service.IDocumentFolderService;
import com.promanage.service.IDocumentService;
import com.promanage.service.search.SearchIndexingService;
import com.promanage.service.IDocumentVersionService;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * 文档服务实现类。
 * <p>
 * 负责文档的创建、查询、更新、删除功能，并协调各个专门服务：
 * <ul>
 *   <li>DocumentSearchService - 文档搜索和查询</li>
 *   <li>DocumentPermissionService - 权限验证</li>
 *   <li>DocumentTagManagementService - 标签管理</li>
 *   <li>DocumentStatisticsService - 统计信息</li>
 * </ul>
 * </p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class DocumentServiceImpl implements IDocumentService {

    private final DocumentMapper documentMapper;
    private final IDocumentFolderService documentFolderService;
    private final IProjectService projectService;
    private final DocumentSearchService documentSearchService;
    private final DocumentPermissionService documentPermissionService;
    private final DocumentTagManagementService documentTagManagementService;
    private final DocumentStatisticsService documentStatisticsService;
    private final IDocumentFavoriteService documentFavoriteService;
    private final IDocumentAccessLogService documentAccessLogService;
    private final SearchIndexingService searchIndexingService;

    // UploadProperties 将通过构造函数注入，但需要使用 @Autowired 以支持可选注入
    @Autowired(required = false)
    private UploadProperties uploadProperties;

    @Autowired
    private IDocumentVersionService documentVersionService;

    // Conditionally injected - MinioService bean only exists when minio.enabled=true
    @Autowired(required = false)
    private MinioService minioService;

    @Value("${minio.enabled:false}")
    private boolean minioEnabled;

    @Value("${promanage.upload.local-dir:./data/uploads}")
    private String localUploadDir;

    @Override
    public Document getById(final Long id, final Long userId, final boolean incrementView) {
        log.info("查询文档详情, id={}, userId={}, incrementView={}", id, userId, incrementView);

        documentPermissionService.validateDocumentAccess(id, userId);

        final Document document = getByIdWithoutView(id);

        if (incrementView) {
            final Integer latestViewCount = documentStatisticsService.incrementViewCount(id);
            if (latestViewCount != null) {
                document.setViewCount(latestViewCount);
            }

            // Record view access for recent-documents tracking
            documentAccessLogService.recordAccess(userId, id, "VIEW");
        }

        return document;
    }

    @Override
    public Document createDocument(final Long projectId, final CreateDocumentRequest request, final Long creatorId) {
        log.info("创建文档, projectId={}, creatorId={}", projectId, creatorId);

        documentPermissionService.validateProjectCreateAccess(projectId, creatorId);

        final Document document = new Document();
        document.setTitle(request.getTitle());
        document.setContent(request.getContent());
        document.setContentType(request.getContentType());
        document.setSummary(request.getSummary());
        document.setType(request.getType());
        document.setCategoryId(request.getCategoryId());
        document.setProjectId(projectId);
        document.setFolderId(request.getFolderId() != null ? request.getFolderId() : 0L);
        document.setIsTemplate(request.getIsTemplate());
        document.setPriority(request.getPriority());
        document.setCreatorId(creatorId);
        final Long documentId = create(document);

        documentTagManagementService.syncDocumentTags(documentId, request.getTags(), projectId, creatorId);

        return getByIdWithoutView(documentId);
    }

    @Override
    @CacheEvict(value = "documents", key = "#id")
    public void publish(final Long id, final Long updaterId) {
        log.info("发布文档, id={}, updaterId={}", id, updaterId);

        documentPermissionService.validateDocumentUpdateAccess(id, updaterId);

        updateStatus(id, DocumentStatus.PUBLISHED, updaterId);

        log.info("发布文档成功, id={}", id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    @CacheEvict(value = "documents", key = "#id")
    public void archive(final Long id, final Long updaterId) {
        log.info("归档文档, id={}, updaterId={}", id, updaterId);

        documentPermissionService.validateDocumentUpdateAccess(id, updaterId);

        updateStatus(id, DocumentStatus.ARCHIVED, updaterId);

        log.info("归档文档成功, id={}", id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    @CacheEvict(value = "documents", key = "#id")
    public void updateStatus(final Long id, final DocumentStatus status, final Long updaterId) {
        log.info("更新文档状态, id={}, status={}, updaterId={}", id, status, updaterId);

        if (status == null) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "状态值无效");
        }

        documentPermissionService.validateDocumentUpdateAccess(id, updaterId);

        final Document document = getByIdWithoutView(id);

        document.setStatus(status.getCode());
        documentMapper.updateById(document);

        log.info("更新文档状态成功, id={}, status={}", id, status);
    }

    public void delete(final Long id, final Long deleterId) {
        log.info("删除文档, id={}, deleterId={}", id, deleterId);

        documentPermissionService.validateDocumentDeleteAccess(id, deleterId);

        getByIdWithoutView(id);

        final Document update = new Document();
        update.setId(id);
        update.setDeletedBy(deleterId);
        documentMapper.updateById(update);

        documentMapper.deleteById(id);

        triggerDeleteDocument(id);

        log.info("删除文档成功, id={}", id);
    }

    @Override
    public void delete(final Long id) {
        delete(id, SecurityUtils.getCurrentUserId().orElse(null));
    }

    public Document getByIdWithoutView(final Long id) {
        log.info("查询文档详情(不增加浏览次数), id={}", id);

        if (id == null) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "文档ID不能为空");
        }

        final Document document = documentMapper.selectById(id);
        if (document == null) {
            log.warn("文档不存在, id={}", id);
            throw new BusinessException(ResultCode.PARAM_ERROR, "文档不存在");
        }

        return document;
    }

    public PageResult<Document> listDocuments(final Long projectId, final Integer page, final Integer size) {
        return listDocuments(page, size, null, projectId, null, null);
    }

    public PageResult<Document> listDocuments(final Integer page, final Integer pageSize, final String keyword,
                                               final Long projectId, final String type, final Integer status) {
        return documentSearchService.listDocuments(page, pageSize, keyword, projectId, type, status);
    }

    public List<Document> searchByKeyword(final String keyword) {
        return documentSearchService.searchByKeyword(keyword);
    }

    @Override
    public PageResult<Document> listByProject(final Long projectId, final Integer page, final Integer pageSize, final Long userId) {
        log.info("查询项目文档列表, projectId={}, page={}, pageSize={}, userId={}", projectId, page, pageSize, userId);

        documentPermissionService.validateProjectAccess(projectId, userId);

        if (projectId == null) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "项目ID不能为空");
        }

        return documentSearchService.listByProject(projectId, page, pageSize);
    }

    @Override
    public List<Document> listByProject(final Long projectId, final Long userId) {
        log.info("查询项目的所有文档, projectId={}, userId={}", projectId, userId);

        documentPermissionService.validateProjectAccess(projectId, userId);

        if (projectId == null) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "项目ID不能为空");
        }

        return documentSearchService.listByProject(projectId);
    }

    @Override
    public List<Document> listByCreator(final Long creatorId, final Long userId) {
        log.info("查询用户创建的文档, creatorId={}, userId={}", creatorId, userId);
        return documentSearchService.listByCreator(creatorId);
    }

    @Override
    public int countByProject(final Long projectId, final Long userId) {
        log.info("统计项目文档数量, projectId={}, userId={}", projectId, userId);

        documentPermissionService.validateProjectAccess(projectId, userId);

        return documentSearchService.countByProject(projectId);
    }

    @Override
    public int countByCreator(final Long creatorId, final Long userId) {
        log.info("统计用户创建的文档数量, creatorId={}, userId={}", creatorId, userId);

        documentPermissionService.validateCreatorAccess(creatorId, userId);

        return documentSearchService.countByCreator(creatorId);
    }

    @Override
    @Transactional(readOnly = true)
    public PageResult<Document> listAllDocuments(final Integer page, final Integer pageSize,
                                                 final Long projectId, final String status, final String keyword) {
        return documentSearchService.listAllDocuments(page, pageSize, projectId, status, keyword);
    }

    @Override
    public PageResult<Document> searchDocuments(final DocumentSearchRequest request, final Long userId) {
        log.info("搜索文档, userId={}", userId);

        if (userId == null) {
            throw new BusinessException(ResultCode.UNAUTHORIZED, "用户未登录");
        }

        return documentSearchService.searchDocuments(request);
    }

    @Override
    public int getWeeklyViewCount(final Long documentId, final Long userId) {
        log.info("获取文档周浏览量, documentId={}, userId={}", documentId, userId);

        documentPermissionService.validateDocumentAccess(documentId, userId);

        return documentStatisticsService.getWeeklyViewCount(documentId);
    }

    @Override
    @Transactional(readOnly = true)
    public Map<Long, String> getProjectNames(final List<Long> projectIds, final Long userId) {
        log.info("批量获取项目名称, projectIds={}, userId={}", projectIds, userId);

        if (projectIds == null || projectIds.isEmpty()) {
            return Collections.emptyMap();
        }

        try {
            final List<Project> projects = projectService.listByIds(projectIds);

            for (final Project project : projects) {
                documentPermissionService.validateProjectAccess(project.getId(), userId);
            }

            return projects.stream()
                    .collect(Collectors.toMap(
                            Project::getId,
                            Project::getName,
                            (existing, replacement) -> existing
                    ));
        } catch (Exception e) {
            log.error("批量获取项目名称失败, projectIds={}", projectIds, e);
            return Collections.emptyMap();
        }
    }

    @Override
    public Document upload(final DocumentUploadRequest request, final Long uploaderId) throws IOException {
        log.info("上传文档, uploaderId={}", uploaderId);

        if (uploaderId == null) {
            throw new BusinessException(ResultCode.UNAUTHORIZED, "用户未登录");
        }
        if (request == null || request.getProjectId() == null) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "项目ID不能为空");
        }
        final MultipartFile file = request.getFile();
        if (file == null || file.isEmpty()) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "上传文件不能为空");
        }

        // 验证文件大小和类型
        validateUploadFile(file);

        documentPermissionService.validateProjectCreateAccess(request.getProjectId(), uploaderId);

        final Document document = new Document();
        document.setProjectId(request.getProjectId());
        document.setFolderId(request.getFolderId() != null ? request.getFolderId() : 0L);
        document.setCreatorId(uploaderId);
        document.setTitle(StringUtils.isNotBlank(request.getTitle()) ? request.getTitle() : file.getOriginalFilename());
        document.setSummary(request.getDescription());
        document.setType("Other");
        document.setContentType(StringUtils.defaultIfBlank(file.getContentType(), MediaType.APPLICATION_OCTET_STREAM_VALUE));
        document.setFileSize(file.getSize());
        document.setFileUrl(resolveFileUrl(file));
        setDefaultDocumentValues(document);
        documentMapper.insert(document);
        return document;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    @CacheEvict(value = {"documents", "documentVersions"}, allEntries = true)
    public DocumentVersion uploadVersion(final Long documentId, final MultipartFile file, final String changes, final Long updaterId) throws IOException {
        log.info("上传文档新版本, documentId={}, updaterId={}", documentId, updaterId);

        if (updaterId == null) {
            throw new BusinessException(ResultCode.UNAUTHORIZED, "用户未登录");
        }
        if (documentId == null) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "文档ID不能为空");
        }
        if (file == null || file.isEmpty()) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "上传文件不能为空");
        }

        // 验证文档更新权限
        documentPermissionService.validateDocumentUpdateAccess(documentId, updaterId);

        final Document document = documentMapper.selectById(documentId);
        if (document == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "文档不存在");
        }

        // 验证文件大小和类型
        validateUploadFile(file);

        // 保存文件
        final String fileUrl = resolveFileUrl(file);

        // 计算新版本号
        final String currentVersion = document.getCurrentVersion();
        final String newVersion = generateNextVersion(currentVersion);

        // 插入 DocumentVersion 记录
        final DocumentVersion versionRecord = new DocumentVersion();
        versionRecord.setDocumentId(documentId);
        versionRecord.setVersionNumber(newVersion);
        versionRecord.setTitle(document.getTitle());
        versionRecord.setChangeLog(StringUtils.isNotBlank(changes) ? changes : "上传新文件版本");
        versionRecord.setFileUrl(fileUrl);
        versionRecord.setFileSize(file.getSize());
        versionRecord.setContentType(StringUtils.defaultIfBlank(file.getContentType(), MediaType.APPLICATION_OCTET_STREAM_VALUE));
        versionRecord.setIsCurrent(true);
        versionRecord.setCreatorId(updaterId);

        // 创建版本
        documentVersionService.createVersion(versionRecord, updaterId);

        // 更新父文档记录
        document.setCurrentVersion(newVersion);
        document.setFileUrl(fileUrl);
        document.setFileSize(file.getSize());
        document.setContentType(StringUtils.defaultIfBlank(file.getContentType(), MediaType.APPLICATION_OCTET_STREAM_VALUE));
        documentMapper.updateById(document);

        // 触发索引更新
        triggerIndexDocument(document);

        return versionRecord;
    }

    private String generateNextVersion(final String currentVersion) {
        if (StringUtils.isBlank(currentVersion)) {
            return "1.0";
        }
        try {
            final String[] parts = currentVersion.split("\\.");
            if (parts.length >= 2) {
                final int minor = Integer.parseInt(parts[parts.length - 1]);
                final StringBuilder sb = new StringBuilder();
                for (int i = 0; i < parts.length - 1; i++) {
                    sb.append(parts[i]).append('.');
                }
                sb.append(minor + 1);
                return sb.toString();
            }
            return currentVersion + ".1";
        } catch (NumberFormatException e) {
            log.warn("解析版本号失败: {}", currentVersion, e);
            return currentVersion + ".1";
        }
    }


    @Override
    public DocumentDownloadInfo getDownloadInfo(final Long id, final Long userId) {
        log.info("获取文档下载信息, id={}, userId={}", id, userId);

        if (userId == null) {
            throw new BusinessException(ResultCode.UNAUTHORIZED, "用户未登录");
        }

        documentPermissionService.validateDocumentAccess(id, userId);
        final Document document = getByIdWithoutView(id);
        final DocumentDownloadInfo info = new DocumentDownloadInfo();
        info.setFileUrl(resolveDownloadUrl(document.getFileUrl()));
        info.setFileName(document.getTitle());
        info.setFileSize(document.getFileSize());
        info.setContentType(StringUtils.defaultIfBlank(document.getContentType(), MediaType.APPLICATION_OCTET_STREAM_VALUE));
        return info;
    }

    @Override
    public void downloadDocument(final Long id, final Long userId, final HttpServletResponse response) throws IOException {
        log.info("下载文档, id={}, userId={}", id, userId);
        if (userId == null) {
            throw new BusinessException(ResultCode.UNAUTHORIZED, "用户未登录");
        }
        documentPermissionService.validateDocumentAccess(id, userId);
        final Document document = getByIdWithoutView(id);
        if (StringUtils.isBlank(document.getFileUrl())) {
            throw new BusinessException(ResultCode.NOT_FOUND, "文档文件不存在");
        }

        final String encodedFilename = URLEncoder.encode(
                StringUtils.defaultIfBlank(document.getTitle(), "document"),
                StandardCharsets.UTF_8
        );
        response.setHeader(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename*=UTF-8''" + encodedFilename);
        final String downloadUrl = resolveDownloadUrl(document.getFileUrl());
        response.sendRedirect(downloadUrl);

        // Record download access for recent-documents tracking
        documentAccessLogService.recordAccess(userId, id, "DOWNLOAD");
    }

    @Override
    public boolean isFavorited(final Long documentId, final Long userId) {
        log.info("检查文档收藏状态, documentId={}, userId={}", documentId, userId);
        return documentFavoriteService.isFavorited(documentId, userId);
    }

    @Override
    public int getFavoriteCount(final Long documentId, final Long userId) {
        log.info("获取文档收藏数量, documentId={}, userId={}", documentId, userId);
        return documentFavoriteService.getFavoriteCount(documentId);
    }

    private void validateDocument(final Document document, final boolean isCreate) {
        if (document == null) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "文档信息不能为空");
        }

        if (isCreate) {
            if (StringUtils.isBlank(document.getTitle())) {
                throw new BusinessException(ResultCode.PARAM_ERROR, "文档标题不能为空");
            }
            if (StringUtils.isBlank(document.getType())) {
                throw new BusinessException(ResultCode.PARAM_ERROR, "文档类型不能为空");
            }
            if (document.getProjectId() == null) {
                throw new BusinessException(ResultCode.PARAM_ERROR, "项目ID不能为空");
            }
            if (document.getCreatorId() == null) {
                throw new BusinessException(ResultCode.PARAM_ERROR, "创建人ID不能为空");
            }
        }

        if (StringUtils.isNotBlank(document.getTitle()) && document.getTitle().length() > 200) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "文档标题长度不能超过200");
        }
    }

    private void setDefaultDocumentValues(final Document document) {
        if (document.getStatus() == null) {
            document.setStatus(0);
        }
        if (StringUtils.isBlank(document.getCurrentVersion())) {
            document.setCurrentVersion("1.0.0");
        }
        if (document.getViewCount() == null) {
            document.setViewCount(0);
        }
        if (document.getFolderId() == null) {
            document.setFolderId(0L);
        }
        if (document.getIsTemplate() == null) {
            document.setIsTemplate(false);
        }
        if (StringUtils.isBlank(document.getContentType())) {
            document.setContentType("markdown");
        }
    }

    @Override
    public Long create(final Document document) {
        validateDocument(document, true);
        setDefaultDocumentValues(document);
        documentMapper.insert(document);
        triggerIndexDocument(document);
        return document.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    @CacheEvict(value = "documents", key = "#documentId")
    public Document updateDocument(final Long documentId, final UpdateDocumentRequest request, final Long updaterId) {
        log.info("更新文档, documentId={}, updaterId={}", documentId, updaterId);

        documentPermissionService.validateDocumentUpdateAccess(documentId, updaterId);

        final Document existing = getByIdWithoutView(documentId);

        final boolean contentChanged = request.getContent() != null
                && !request.getContent().equals(existing.getContent());

        // Enforce mandatory changelog when content changes
        if (contentChanged && StringUtils.isBlank(request.getChangelog())) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "文档内容发生变更时，必须提供变更说明（changelog）");
        }

        final Document update = new Document();
        update.setId(documentId);
        update.setTitle(request.getTitle());
        update.setContent(request.getContent());
        update.setContentType(request.getContentType());
        update.setSummary(request.getSummary());
        update.setType(request.getType());
        update.setCategoryId(request.getCategoryId());
        update.setFolderId(request.getFolderId());
        update.setPriority(request.getPriority());
        documentMapper.updateById(update);

        // 应用状态变更（若请求包含 status 字段）
        if (request.getStatus() != null) {
            updateStatus(documentId, request.getStatus(), updaterId);
        }

        if (contentChanged) {
            documentVersionService.autoCreateVersion(
                documentId,
                request.getChangelog(),
                    updaterId
            );
        }

        log.info("文档更新成功, documentId={}, contentChanged={}", documentId, contentChanged);

        // Record edit access for recent-documents tracking
        documentAccessLogService.recordAccess(updaterId, documentId, "EDIT");

        triggerIndexDocument(getByIdWithoutView(documentId));

        return getByIdWithoutView(documentId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    @CacheEvict(value = "documents", key = "#documentId")
    public Document autosave(final Long documentId, final AutosaveRequest request, final Long userId) {
        log.info("自动保存文档, documentId={}, userId={}", documentId, userId);

        // Reuse the same permission check as formal update
        documentPermissionService.validateDocumentUpdateAccess(documentId, userId);

        final Document existing = getByIdWithoutView(documentId);

        // Debounce: skip if both title and content are unchanged
        final boolean titleChanged = request.getTitle() != null
                && !request.getTitle().equals(existing.getTitle());
        final boolean contentChanged = request.getContent() != null
                && !request.getContent().equals(existing.getContent());

        if (!titleChanged && !contentChanged) {
            log.info("自动保存跳过（内容未变化）, documentId={}", documentId);
            return existing;
        }

        final Document update = new Document();
        update.setId(documentId);
        update.setTitle(request.getTitle());
        update.setContent(request.getContent());
        documentMapper.updateById(update);

        // Record edit access for recent-documents tracking
        documentAccessLogService.recordAccess(userId, documentId, "EDIT");

        log.info("自动保存成功, documentId={}, titleChanged={}, contentChanged={}",
                documentId, titleChanged, contentChanged);

        triggerIndexDocument(getByIdWithoutView(documentId));

        return getByIdWithoutView(documentId);
    }

    @Override
    public void update(final Long id, final Document document, String changeLog) {
        document.setId(id);
        documentMapper.updateById(document);
        triggerIndexDocument(document);
    }

    @Override
    public void deleteDocument(final Long documentId, final Long deleterId) {
        delete(documentId, deleterId);
    }

    @Override
    public int batchDelete(final List<Long> ids, final Long deleterId) {
        for (final Long id : ids) {
            delete(id, deleterId);
        }
        return ids.size();
    }

    @Override
    public void toggleFavorite(final Long documentId, final Long userId, final boolean favorite) {
        log.info("切换文档收藏状态, documentId={}, userId={}, favorite={}", documentId, userId, favorite);
        documentFavoriteService.toggleFavorite(documentId, userId, favorite);
    }

    /**
     * Resolve file URL for upload: use MinIO when enabled, fall back to local disk storage.
     */
    private String resolveFileUrl(final MultipartFile file) {
        if (minioEnabled && minioService != null) {
            try {
                return minioService.upload(
                        file.getInputStream(),
                        file.getSize(),
                        StringUtils.defaultIfBlank(file.getContentType(), MediaType.APPLICATION_OCTET_STREAM_VALUE)
                );
            } catch (Exception e) {
                log.warn("MinIO upload failed, falling back to local storage: {}", e.getMessage());
                log.debug("MinIO upload exception stack trace", e);
            }
        }
        // Local disk storage fallback
        try {
            // #2 防御纵深: 原始文件名客户端可控（Servlet 容器不保证剥离路径分隔符）——
            // 存储主名改用 UUID，仅保留白名单化的扩展名，并做 normalize + startsWith 目录边界校验（与读端防护对齐）
            final String filename = System.currentTimeMillis() + "-"
                    + UUID.randomUUID().toString().replace("-", "")
                    + extractSafeExtension(file.getOriginalFilename());
            final Path uploadPath = Paths.get(localUploadDir);
            Files.createDirectories(uploadPath);
            final Path targetPath = uploadPath.resolve(filename).normalize();
            final Path uploadRoot = uploadPath.normalize().toAbsolutePath();
            if (!targetPath.toAbsolutePath().startsWith(uploadRoot)) {
                log.warn("上传文件名路径越界已拒绝, originalName={}", file.getOriginalFilename());
                throw new BusinessException(ResultCode.FILE_UPLOAD_FAILED, "非法的文件名");
            }
            Files.copy(file.getInputStream(), targetPath, StandardCopyOption.REPLACE_EXISTING);
            log.info("文件保存到本地磁盘: {}", targetPath.toAbsolutePath());
            return "/api/v1/documents/files/" + filename;
        } catch (IOException e) {
            log.error("文件保存到本地磁盘失败: {}", e.getMessage(), e);
            throw new BusinessException(ResultCode.FILE_UPLOAD_FAILED, "文件保存失败: " + e.getMessage(), e);
        }
    }

    /**
     * #2: 从原始文件名提取白名单化的扩展名（含"."），剥离一切路径成分。
     * 仅用于保留下载时 Content-Type 推断；文件主名已改用 UUID，用户输入不再参与存储路径。
     */
    private String extractSafeExtension(final String originalFilename) {
        if (originalFilename == null || originalFilename.isBlank()) {
            return "";
        }
        final String fileName = Paths.get(originalFilename).getFileName().toString();
        final int dotIndex = fileName.lastIndexOf('.');
        // 无扩展名或以点开头（隐藏文件形态）一律视为无扩展名
        if (dotIndex <= 0) {
            return "";
        }
        final String ext = fileName.substring(dotIndex);
        return ext.matches("\\.[A-Za-z0-9]{1,10}") ? ext : "";
    }

    /**
     * Resolve download URL: generate presigned URL when MinIO is enabled, return stored URL otherwise.
     */
    private String resolveDownloadUrl(final String fileUrl) {
        if (minioEnabled && minioService != null && !fileUrl.startsWith("/api/v1/")) {
            try {
                return minioService.generatePresignedGetUrl(fileUrl);
            } catch (Exception e) {
                log.warn("MinIO presigned URL generation failed, returning stored key: {}", e.getMessage());
                log.debug("MinIO presigned URL exception stack trace", e);
            }
        }
        return fileUrl;
    }

    /**
     * 验证上传文件的大小和类型。
     *
     * @param file 上传的文件
     * @throws BusinessException 当文件大小超过限制或类型不在白名单中时抛出
     */
    private void validateUploadFile(final MultipartFile file) {
        // 使用默认值或配置值
        final long maxSize = uploadProperties != null ? uploadProperties.getMaxFileSize() : 524_288_000L; // 默认 500MB

        // 验证文件大小
        if (file.getSize() > maxSize) {
            final String maxSizeMB = String.format("%.2f", maxSize / (1024.0 * 1024.0));
            throw new BusinessException(ResultCode.PARAM_ERROR,
                String.format("文件大小超过限制，最大允许 %sMB", maxSizeMB));
        }

        // 验证文件类型
        final String originalFilename = file.getOriginalFilename();
        if (StringUtils.isBlank(originalFilename)) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "文件名不能为空");
        }

        final String fileExtension = getFileExtension(originalFilename);
        if (StringUtils.isBlank(fileExtension)) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "无法识别文件类型，请确保文件有扩展名");
        }

        // 使用默认白名单或配置白名单
        final List<String> allowedTypes = uploadProperties != null && uploadProperties.getAllowedTypes() != null
            ? uploadProperties.getAllowedTypes()
            : getDefaultAllowedTypes();

        if (!allowedTypes.contains(fileExtension.toLowerCase(Locale.ROOT))) {
            throw new BusinessException(ResultCode.PARAM_ERROR,
                String.format("不支持的文件类型：%s。支持的类型：%s",
                    fileExtension,
                    String.join("、", allowedTypes)));
        }

        log.debug("文件校验通过: 大小={} bytes, 类型={}", file.getSize(), fileExtension);
    }

    /**
     * 获取默认允许的文件类型列表。
     *
     * @return 默认允许的文件类型
     */
    private List<String> getDefaultAllowedTypes() {
        return List.of("pdf", "doc", "docx", "xls", "xlsx", "ppt", "pptx",
            "txt", "md", "csv", "json", "xml", "html",
            "png", "jpg", "jpeg", "gif", "svg", "zip", "rar");
    }

    /**
     * 从文件名中提取扩展名。
     *
     * @param filename 文件名
     * @return 扩展名（不包含点号），如果无扩展名返回空字符串
     */
    private String getFileExtension(final String filename) {
        if (StringUtils.isBlank(filename)) {
            return "";
        }

        final int lastDotIndex = filename.lastIndexOf('.');
        if (lastDotIndex == -1 || lastDotIndex == filename.length() - 1) {
            return "";
        }

        return filename.substring(lastDotIndex + 1);
    }

    private void triggerIndexDocument(final Document document) {
        if (document == null || document.getId() == null) {
            return;
        }
        try {
            searchIndexingService.indexDocument(document);
        } catch (Exception e) {
            log.warn("Search index update skipped for document id={}, error={}", document.getId(), e.getMessage());
            log.debug("Search index update exception stack trace", e);
        }
    }

    private void triggerDeleteDocument(final Long documentId) {
        if (documentId == null) {
            return;
        }
        try {
            searchIndexingService.deleteDocument(documentId);
        } catch (Exception e) {
            log.warn("Search index delete skipped for document id={}, error={}", documentId, e.getMessage());
            log.debug("Search index delete exception stack trace", e);
        }
    }
}
