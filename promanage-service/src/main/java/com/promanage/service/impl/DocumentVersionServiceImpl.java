package com.promanage.service.impl;

import com.promanage.common.exception.BusinessException;
import com.promanage.common.domain.ResultCode;
import com.promanage.service.entity.Document;
import com.promanage.service.entity.DocumentVersion;
import com.promanage.service.mapper.DocumentMapper;
import com.promanage.service.mapper.DocumentVersionMapper;
import com.promanage.service.service.IDocumentVersionService;
import com.promanage.service.service.IPermissionService;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Slf4j
@Service
public class DocumentVersionServiceImpl implements IDocumentVersionService {

    @Autowired
    private DocumentVersionMapper documentVersionMapper;

    @Autowired
    private DocumentMapper documentMapper;

    @Autowired
    private IPermissionService permissionService;

    @Override
    @Cacheable(value = "documentVersions", key = "#documentId")
    public List<DocumentVersion> listVersions(Long documentId, Long userId) {
        log.info("查询文档版本列表, documentId={}, userId={}", documentId, userId);

        if (documentId == null) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "文档ID不能为空");
        }

        validateDocumentAccess(documentId, userId);

        return documentVersionMapper.findByDocumentId(documentId);
    }

    @Override
    @Cacheable(value = "documentVersions", key = "#documentId + ':' + #version")
    public DocumentVersion getVersion(Long documentId, String version, Long userId) {
        log.info("查询文档版本, documentId={}, version={}, userId={}", documentId, version, userId);

        if (documentId == null || StringUtils.isBlank(version)) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "文档ID和版本号不能为空");
        }

        validateDocumentAccess(documentId, userId);

        DocumentVersion documentVersion = documentVersionMapper.findByDocumentIdAndVersion(documentId, version);
        if (documentVersion == null) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "文档版本不存在");
        }

        return documentVersion;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    @CacheEvict(value = "documentVersions", allEntries = true)
    public Long createVersion(DocumentVersion documentVersion, Long creatorId) {
        log.info("创建文档版本, documentId={}, version={}, creatorId={}",
                documentVersion.getDocumentId(), documentVersion.getVersionNumber(), creatorId);

        if (documentVersion.getDocumentId() == null || StringUtils.isBlank(documentVersion.getVersionNumber())) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "文档ID和版本号不能为空");
        }

        validateDocumentUpdateAccess(documentVersion.getDocumentId(), creatorId);

        documentVersion.setCreatorId(creatorId);
        documentVersionMapper.insert(documentVersion);

        log.info("创建文档版本成功, id={}", documentVersion.getId());
        return documentVersion.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    @CacheEvict(value = {"documents", "documentVersions"}, allEntries = true)
    public Document rollbackToVersion(Long documentId, String version, Long updaterId) {
        log.info("回滚文档到指定版本, documentId={}, version={}, updaterId={}", documentId, version, updaterId);

        validateDocumentUpdateAccess(documentId, updaterId);

        Document document = documentMapper.selectById(documentId);
        if (document == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "文档不存在");
        }

        DocumentVersion targetVersion = getVersion(documentId, version, updaterId);

        document.setContent(targetVersion.getContent());
        document.setFileUrl(targetVersion.getFileUrl());

        String newVersion = generateNextVersion(document.getCurrentVersion());
        document.setCurrentVersion(newVersion);

        documentMapper.updateById(document);

        DocumentVersion newVersionRecord = new DocumentVersion();
        newVersionRecord.setDocumentId(documentId);
        newVersionRecord.setVersionNumber(newVersion);
        newVersionRecord.setContent(targetVersion.getContent());
        newVersionRecord.setChangeLog("回滚到版本 " + version);
        newVersionRecord.setFileUrl(targetVersion.getFileUrl());
        newVersionRecord.setCreatorId(updaterId);
        documentVersionMapper.insert(newVersionRecord);

        log.info("回滚文档成功, documentId={}, targetVersion={}, newVersion={}", documentId, version, newVersion);
        return document;
    }

    private void validateDocumentAccess(Long documentId, Long userId) {
        if (userId == null) {
            throw new BusinessException(ResultCode.UNAUTHORIZED, "用户未登录");
        }
        Document document = documentMapper.selectById(documentId);
        if (document == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "文档不存在");
        }
        if (!permissionService.isProjectMember(document.getProjectId(), userId)) {
            throw new BusinessException(ResultCode.FORBIDDEN, "无权访问此文档");
        }
    }

    private void validateDocumentUpdateAccess(Long documentId, Long userId) {
        if (userId == null) {
            throw new BusinessException(ResultCode.UNAUTHORIZED, "用户未登录");
        }
        Document document = documentMapper.selectById(documentId);
        if (document == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "文档不存在");
        }
        if (document.getCreatorId().equals(userId)) {
            return;
        }
        if (!permissionService.isProjectAdmin(document.getProjectId(), userId)) {
            throw new BusinessException(ResultCode.FORBIDDEN, "只有文档创建者或项目管理员可以更新文档");
        }
    }

    private String generateNextVersion(String currentVersion) {
        if (StringUtils.isBlank(currentVersion)) {
            return "1.0.0";
        }
        try {
            String[] parts = currentVersion.split("\\.");
            if (parts.length == 3) {
                int patch = Integer.parseInt(parts[2]);
                return parts[0] + "." + parts[1] + "." + (patch + 1);
            }
        } catch (Exception e) {
            log.warn("解析版本号失败: {}", currentVersion, e);
        }
        return currentVersion + ".1";
    }
}
