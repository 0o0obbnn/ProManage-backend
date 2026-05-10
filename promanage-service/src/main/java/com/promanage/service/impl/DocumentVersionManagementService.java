package com.promanage.service.impl;

import com.promanage.service.entity.Document;
import com.promanage.service.entity.DocumentVersion;
import com.promanage.service.mapper.DocumentVersionMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 文档版本管理服务。
 * <p>
 * 负责文档版本管理，包括：
 * <ul>
 *   <li>创建新版本</li>
 *   <li>版本号生成</li>
 *   <li>版本历史记录</li>
 * </ul>
 * </p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class DocumentVersionManagementService {

    private final DocumentVersionMapper documentVersionMapper;

    /**
     * 创建初始版本
     */
    @Transactional(rollbackFor = Exception.class)
    public void createInitialVersion(Document document) {
        log.info("创建文档初始版本, documentId={}, version={}", document.getId(), document.getCurrentVersion());

        DocumentVersion version = new DocumentVersion();
        version.setDocumentId(document.getId());
        version.setVersionNumber(document.getCurrentVersion());
        version.setTitle(document.getTitle());
        version.setContent(document.getContent());
        version.setContentType(document.getContentType());
        version.setChangeLog("初始版本");
        version.setFileUrl(document.getFileUrl());
        version.setFileSize(document.getFileSize());
        version.setCreatorId(document.getCreatorId());
        version.setIsCurrent(true);
        documentVersionMapper.insert(version);

        log.info("创建文档初始版本成功, documentId={}", document.getId());
    }

    /**
     * 创建新版本
     */
    @Transactional(rollbackFor = Exception.class)
    public void createNewVersion(Document document, String changeLog, Long updaterId) {
        log.info("创建文档新版本, documentId={}, currentVersion={}", document.getId(), document.getCurrentVersion());

        String newVersion = generateNextVersion(document.getCurrentVersion());

        DocumentVersion newVersionRecord = new DocumentVersion();
        newVersionRecord.setDocumentId(document.getId());
        newVersionRecord.setVersionNumber(newVersion);
        newVersionRecord.setTitle(document.getTitle());
        newVersionRecord.setContent(document.getContent());
        newVersionRecord.setContentType(document.getContentType());
        newVersionRecord.setChangeLog(StringUtils.isNotBlank(changeLog) ? changeLog : "文档更新");
        newVersionRecord.setFileUrl(document.getFileUrl());
        newVersionRecord.setFileSize(document.getFileSize());
        newVersionRecord.setCreatorId(updaterId != null ? updaterId : document.getCreatorId());
        documentVersionMapper.insert(newVersionRecord);

        log.info("创建文档新版本成功, documentId={}, newVersion={}", document.getId(), newVersion);
    }

    /**
     * 生成下一个版本号
     * 简化版本: 1.0.0 -> 1.0.1
     */
    public String generateNextVersion(String currentVersion) {
        if (StringUtils.isBlank(currentVersion)) {
            return "1.0.0";
        }

        try {
            String[] parts = currentVersion.split("\\.");
            if (parts.length == 3) {
                int major = Integer.parseInt(parts[0]);
                int minor = Integer.parseInt(parts[1]);
                int patch = Integer.parseInt(parts[2]);
                return major + "." + minor + "." + (patch + 1);
            }
        } catch (Exception e) {
            log.warn("解析版本号失败, currentVersion={}", currentVersion, e);
        }

        return "1.0.0";
    }

    /**
     * 更新文档的当前版本号
     */
    public void updateDocumentVersion(Document document) {
        String newVersion = generateNextVersion(document.getCurrentVersion());
        document.setCurrentVersion(newVersion);
        log.debug("更新文档版本号, documentId={}, newVersion={}", document.getId(), newVersion);
    }
}
