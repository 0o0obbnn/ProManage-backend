package com.promanage.service.impl;

import com.promanage.common.domain.ResultCode;
import com.promanage.common.enums.DocumentStatus;
import com.promanage.common.exception.BusinessException;
import com.promanage.common.result.PageResult;
import com.promanage.infrastructure.security.SecurityUtils;
import com.promanage.service.IProjectService;
import com.promanage.service.dto.request.CreateDocumentRequest;
import com.promanage.service.dto.request.DocumentSearchRequest;
import com.promanage.service.dto.request.DocumentUploadRequest;
import com.promanage.service.dto.request.UpdateDocumentRequest;
import com.promanage.service.dto.response.DocumentDownloadInfo;
import com.promanage.service.dto.response.DocumentFolderDTO;
import com.promanage.service.entity.Document;
import com.promanage.service.entity.DocumentFolder;
import com.promanage.service.entity.Project;
import com.promanage.service.infrastructure.minio.MinioService;
import com.promanage.service.mapper.DocumentMapper;
import com.promanage.service.service.IDocumentFavoriteService;
import com.promanage.service.service.IDocumentFolderService;
import com.promanage.service.service.IDocumentService;
import com.promanage.service.service.IDocumentVersionService;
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
import java.util.Collections;
import java.util.List;
import java.util.Map;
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

    @Autowired
    private IDocumentVersionService documentVersionService;

    // Conditionally injected - MinioService bean only exists when minio.enabled=true
    @Autowired(required = false)
    private MinioService minioService;

    @Value("${minio.enabled:false}")
    private boolean minioEnabled;

    @Override
    public Document getById(Long id, Long userId, boolean incrementView) {
        log.info("查询文档详情, id={}, userId={}, incrementView={}", id, userId, incrementView);

        documentPermissionService.validateDocumentAccess(id, userId);

        Document document = getByIdWithoutView(id);

        if (incrementView) {
            Integer latestViewCount = documentStatisticsService.incrementViewCount(id);
            if (latestViewCount != null) {
                document.setViewCount(latestViewCount);
            }
        }

        return document;
    }

    @Override
    public Document createDocument(Long projectId, CreateDocumentRequest request, Long creatorId) {
        log.info("创建文档, projectId={}, creatorId={}", projectId, creatorId);

        documentPermissionService.validateProjectCreateAccess(projectId, creatorId);

        Document document = new Document();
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
        Long documentId = create(document);

        documentTagManagementService.syncDocumentTags(documentId, request.getTags(), projectId, creatorId);

        return getByIdWithoutView(documentId);
    }

    @CacheEvict(value = "documents", key = "#id")
    public void publish(Long id, Long updaterId) {
        log.info("发布文档, id={}, updaterId={}", id, updaterId);

        documentPermissionService.validateDocumentUpdateAccess(id, updaterId);

        updateStatus(id, DocumentStatus.PUBLISHED, updaterId);

        log.info("发布文档成功, id={}", id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    @CacheEvict(value = "documents", key = "#id")
    public void archive(Long id, Long updaterId) {
        log.info("归档文档, id={}, updaterId={}", id, updaterId);

        documentPermissionService.validateDocumentUpdateAccess(id, updaterId);

        updateStatus(id, DocumentStatus.ARCHIVED, updaterId);

        log.info("归档文档成功, id={}", id);
    }

    @Transactional(rollbackFor = Exception.class)
    @CacheEvict(value = "documents", key = "#id")
    public void updateStatus(Long id, DocumentStatus status, Long updaterId) {
        log.info("更新文档状态, id={}, status={}, updaterId={}", id, status, updaterId);

        if (status == null) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "状态值无效");
        }

        documentPermissionService.validateDocumentUpdateAccess(id, updaterId);

        Document document = getByIdWithoutView(id);

        document.setStatus(status.getCode());
        documentMapper.updateById(document);

        log.info("更新文档状态成功, id={}, status={}", id, status);
    }

    public void delete(Long id, Long deleterId) {
        log.info("删除文档, id={}, deleterId={}", id, deleterId);

        documentPermissionService.validateDocumentDeleteAccess(id, deleterId);

        getByIdWithoutView(id);

        Document update = new Document();
        update.setId(id);
        update.setDeletedBy(deleterId);
        documentMapper.updateById(update);

        documentMapper.deleteById(id);

        log.info("删除文档成功, id={}", id);
    }

    @Override
    public void delete(Long id) {
        delete(id, SecurityUtils.getCurrentUserId().orElse(null));
    }

    public Document getByIdWithoutView(Long id) {
        log.info("查询文档详情(不增加浏览次数), id={}", id);

        if (id == null) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "文档ID不能为空");
        }

        Document document = documentMapper.selectById(id);
        if (document == null) {
            log.warn("文档不存在, id={}", id);
            throw new BusinessException(ResultCode.PARAM_ERROR, "文档不存在");
        }

        return document;
    }

    public PageResult<Document> listDocuments(Long projectId, Integer page, Integer size) {
        return listDocuments(page, size, null, projectId, null, null);
    }

    public PageResult<Document> listDocuments(Integer page, Integer pageSize, String keyword,
                                               Long projectId, String type, Integer status) {
        return documentSearchService.listDocuments(page, pageSize, keyword, projectId, type, status);
    }

    public List<Document> searchByKeyword(String keyword) {
        return documentSearchService.searchByKeyword(keyword);
    }

    @Override
    public PageResult<Document> listByProject(Long projectId, Integer page, Integer pageSize, Long userId) {
        log.info("查询项目文档列表, projectId={}, page={}, pageSize={}, userId={}", projectId, page, pageSize, userId);

        documentPermissionService.validateProjectAccess(projectId, userId);

        if (projectId == null) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "项目ID不能为空");
        }

        return documentSearchService.listByProject(projectId, page, pageSize);
    }

    @Override
    public List<Document> listByProject(Long projectId, Long userId) {
        log.info("查询项目的所有文档, projectId={}, userId={}", projectId, userId);

        documentPermissionService.validateProjectAccess(projectId, userId);

        if (projectId == null) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "项目ID不能为空");
        }

        return documentSearchService.listByProject(projectId);
    }

    @Override
    public List<Document> listByCreator(Long creatorId, Long userId) {
        log.info("查询用户创建的文档, creatorId={}, userId={}", creatorId, userId);
        return documentSearchService.listByCreator(creatorId);
    }

    @Override
    public int countByProject(Long projectId, Long userId) {
        log.info("统计项目文档数量, projectId={}, userId={}", projectId, userId);

        documentPermissionService.validateProjectAccess(projectId, userId);

        return documentSearchService.countByProject(projectId);
    }

    @Override
    public int countByCreator(Long creatorId, Long userId) {
        log.info("统计用户创建的文档数量, creatorId={}, userId={}", creatorId, userId);

        documentPermissionService.validateCreatorAccess(creatorId, userId);

        return documentSearchService.countByCreator(creatorId);
    }

    @Override
    @Transactional(readOnly = true)
    public PageResult<Document> listAllDocuments(Integer page, Integer pageSize,
                                                 Long projectId, String status, String keyword) {
        return documentSearchService.listAllDocuments(page, pageSize, projectId, status, keyword);
    }

    @Override
    public PageResult<Document> searchDocuments(DocumentSearchRequest request, Long userId) {
        log.info("搜索文档, userId={}", userId);

        if (userId == null) {
            throw new BusinessException(ResultCode.UNAUTHORIZED, "用户未登录");
        }

        return documentSearchService.searchDocuments(request);
    }

    @Override
    public int getWeeklyViewCount(Long documentId, Long userId) {
        log.info("获取文档周浏览量, documentId={}, userId={}", documentId, userId);

        documentPermissionService.validateDocumentAccess(documentId, userId);

        return documentStatisticsService.getWeeklyViewCount(documentId);
    }

    @Override
    @Transactional(readOnly = true)
    public Map<Long, String> getProjectNames(List<Long> projectIds, Long userId) {
        log.info("批量获取项目名称, projectIds={}, userId={}", projectIds, userId);

        if (projectIds == null || projectIds.isEmpty()) {
            return Collections.emptyMap();
        }

        try {
            List<Project> projects = projectService.listByIds(projectIds);

            for (Project project : projects) {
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

    public List<DocumentFolder> getDocumentFolders(Long projectId) {
        log.info("获取文档文件夹树形结构, projectId={}", projectId);

        List<IDocumentFolderService.DocumentFolderTreeNode> treeNodes = documentFolderService.getFolderTree(projectId);

        return convertTreeNodesToFolders(treeNodes);
    }

    private List<DocumentFolder> convertTreeNodesToFolders(List<IDocumentFolderService.DocumentFolderTreeNode> treeNodes) {
        // Mock implementation
        return List.of();
    }

    @Override
    public Document upload(DocumentUploadRequest request, Long uploaderId) throws IOException {
        log.info("上传文档, uploaderId={}", uploaderId);

        if (uploaderId == null) {
            throw new BusinessException(ResultCode.UNAUTHORIZED, "用户未登录");
        }
        if (request == null || request.getProjectId() == null) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "项目ID不能为空");
        }
        MultipartFile file = request.getFile();
        if (file == null || file.isEmpty()) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "上传文件不能为空");
        }

        documentPermissionService.validateProjectCreateAccess(request.getProjectId(), uploaderId);

        Document document = new Document();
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
    public DocumentDownloadInfo getDownloadInfo(Long id, Long userId) {
        log.info("获取文档下载信息, id={}, userId={}", id, userId);

        if (userId == null) {
            throw new BusinessException(ResultCode.UNAUTHORIZED, "用户未登录");
        }

        documentPermissionService.validateDocumentAccess(id, userId);
        Document document = getByIdWithoutView(id);
        DocumentDownloadInfo info = new DocumentDownloadInfo();
        info.setFileUrl(resolveDownloadUrl(document.getFileUrl()));
        info.setFileName(document.getTitle());
        info.setFileSize(document.getFileSize());
        info.setContentType(StringUtils.defaultIfBlank(document.getContentType(), MediaType.APPLICATION_OCTET_STREAM_VALUE));
        return info;
    }

    @Override
    public void downloadDocument(Long id, Long userId, HttpServletResponse response) throws IOException {
        log.info("下载文档, id={}, userId={}", id, userId);
        if (userId == null) {
            throw new BusinessException(ResultCode.UNAUTHORIZED, "用户未登录");
        }
        documentPermissionService.validateDocumentAccess(id, userId);
        Document document = getByIdWithoutView(id);
        if (StringUtils.isBlank(document.getFileUrl())) {
            throw new BusinessException(ResultCode.NOT_FOUND, "文档文件不存在");
        }

        String encodedFilename = URLEncoder.encode(
                StringUtils.defaultIfBlank(document.getTitle(), "document"),
                StandardCharsets.UTF_8
        );
        response.setHeader(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename*=UTF-8''" + encodedFilename);
        String downloadUrl = resolveDownloadUrl(document.getFileUrl());
        response.sendRedirect(downloadUrl);
    }

    @Override
    public boolean isFavorited(Long documentId, Long userId) {
        log.info("检查文档收藏状态, documentId={}, userId={}", documentId, userId);
        return documentFavoriteService.isFavorited(documentId, userId);
    }

    @Override
    public int getFavoriteCount(Long documentId, Long userId) {
        log.info("获取文档收藏数量, documentId={}, userId={}", documentId, userId);
        return documentFavoriteService.getFavoriteCount(documentId);
    }

    private void validateDocument(Document document, boolean isCreate) {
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

    private void setDefaultDocumentValues(Document document) {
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
    public Long create(Document document) {
        validateDocument(document, true);
        setDefaultDocumentValues(document);
        documentMapper.insert(document);
        return document.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    @CacheEvict(value = "documents", key = "#documentId")
    public Document updateDocument(Long documentId, UpdateDocumentRequest request, Long updaterId) {
        log.info("更新文档, documentId={}, updaterId={}", documentId, updaterId);

        documentPermissionService.validateDocumentUpdateAccess(documentId, updaterId);

        Document existing = getByIdWithoutView(documentId);

        boolean contentChanged = request.getContent() != null
                && !request.getContent().equals(existing.getContent());

        // Enforce mandatory changelog when content changes
        if (contentChanged) {
            if (StringUtils.isBlank(request.getChangelog())) {
                throw new BusinessException(ResultCode.PARAM_ERROR, "文档内容发生变更时，必须提供变更说明（changelog）");
            }
        }

        Document update = new Document();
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

        if (contentChanged) {
            documentVersionService.autoCreateVersion(
                    documentId,
                    request.getChangelog(),
                    updaterId
            );
        }

        log.info("文档更新成功, documentId={}, contentChanged={}", documentId, contentChanged);
        return getByIdWithoutView(documentId);
    }

    @Override
    public void update(Long id, Document document, String changeLog) {
        document.setId(id);
        documentMapper.updateById(document);
    }

    @Override
    public void deleteDocument(Long documentId, Long deleterId) {
        delete(documentId, deleterId);
    }

    @Override
    public int batchDelete(List<Long> ids, Long deleterId) {
        for (Long id : ids) {
            delete(id, deleterId);
        }
        return ids.size();
    }

    @Override
    public void toggleFavorite(Long documentId, Long userId, boolean favorite) {
        log.info("切换文档收藏状态, documentId={}, userId={}, favorite={}", documentId, userId, favorite);
        documentFavoriteService.toggleFavorite(documentId, userId, favorite);
    }

    /**
     * Resolve file URL for upload: use MinIO when enabled, fall back to placeholder otherwise.
     */
    private String resolveFileUrl(MultipartFile file) {
        if (minioEnabled && minioService != null) {
            try {
                return minioService.upload(
                        file.getInputStream(),
                        file.getSize(),
                        StringUtils.defaultIfBlank(file.getContentType(), MediaType.APPLICATION_OCTET_STREAM_VALUE)
                );
            } catch (Exception e) {
                log.warn("MinIO upload failed, falling back to placeholder URL", e);
            }
        }
        return "/api/v1/documents/files/" + System.currentTimeMillis() + "-" + file.getOriginalFilename();
    }

    /**
     * Resolve download URL: generate presigned URL when MinIO is enabled, return stored URL otherwise.
     */
    private String resolveDownloadUrl(String fileUrl) {
        if (minioEnabled && minioService != null && !fileUrl.startsWith("/api/v1/")) {
            try {
                return minioService.generatePresignedGetUrl(fileUrl);
            } catch (Exception e) {
                log.warn("MinIO presigned URL generation failed, returning stored key", e);
            }
        }
        return fileUrl;
    }
}
