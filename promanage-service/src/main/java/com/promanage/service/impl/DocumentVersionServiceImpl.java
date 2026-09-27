package com.promanage.service.impl;

import com.promanage.common.exception.BusinessException;
import com.promanage.common.domain.ResultCode;
import com.promanage.service.dto.VersionDiffResult;
import com.promanage.service.entity.Document;
import com.promanage.service.entity.DocumentVersion;
import com.promanage.service.mapper.DocumentMapper;
import com.promanage.service.mapper.DocumentVersionMapper;
import com.promanage.service.IDocumentVersionService;
import com.promanage.service.IPermissionService;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Set;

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
    // SP-2(NEW-2) 核实: #documentId 为主键全局唯一(每条版本归属唯一文档/租户),
    // 本类 @Cacheable 的 key 不跨租户污染,无需加 organizationId。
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
        if (!permissionService.isProjectMember(userId, document.getProjectId())) {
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
        if (!permissionService.isProjectAdmin(userId, document.getProjectId())) {
            throw new BusinessException(ResultCode.FORBIDDEN, "只有文档创建者或项目管理员可以更新文档");
        }
    }

    private String generateNextVersion(String currentVersion) {
        if (StringUtils.isBlank(currentVersion)) {
            return "1.0";
        }
        try {
            String[] parts = currentVersion.split("\\.");
            if (parts.length >= 2) {
                int minor = Integer.parseInt(parts[parts.length - 1]);
                StringBuilder sb = new StringBuilder();
                for (int i = 0; i < parts.length - 1; i++) {
                    sb.append(parts[i]).append(".");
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
    @Transactional(rollbackFor = Exception.class)
    @CacheEvict(value = {"documents", "documentVersions"}, allEntries = true)
    public String autoCreateVersion(Long documentId, String changeLog, Long creatorId) {
        log.info("自动创建版本记录, documentId={}, creatorId={}", documentId, creatorId);

        // BOLA防范：在自动生成版本前检查文档的更新权限
        validateDocumentUpdateAccess(documentId, creatorId);

        Document document = documentMapper.selectById(documentId);
        String currentVersion = document.getCurrentVersion();
        String newVersion = generateNextVersion(currentVersion);

        DocumentVersion versionRecord = new DocumentVersion();
        versionRecord.setDocumentId(documentId);
        versionRecord.setVersionNumber(newVersion);
        versionRecord.setTitle(document.getTitle());
        versionRecord.setContent(document.getContent());
        versionRecord.setContentType(document.getContentType());
        versionRecord.setChangeLog(changeLog);
        versionRecord.setFileUrl(document.getFileUrl());
        versionRecord.setFileSize(document.getFileSize());
        versionRecord.setContentHash(computeHash(document.getContent()));
        versionRecord.setIsCurrent(true);
        versionRecord.setCreatorId(creatorId);
        // 清除旧版本的 is_current 标记
        documentVersionMapper.clearCurrentFlag(documentId);

        documentVersionMapper.insert(versionRecord);

        document.setCurrentVersion(newVersion);
        documentMapper.updateById(document);

        log.info("自动创建版本成功, documentId={}, newVersion={}", documentId, newVersion);
        return newVersion;
    }

    @Override
    public VersionDiffResult compareVersions(Long documentId, String fromVersion, String toVersion, Long userId) {
        log.info("比较文档版本差异, documentId={}, fromVersion={}, toVersion={}, userId={}",
                documentId, fromVersion, toVersion, userId);

        if (documentId == null || StringUtils.isBlank(fromVersion) || StringUtils.isBlank(toVersion)) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "文档ID和版本号不能为空");
        }

        validateDocumentAccess(documentId, userId);

        DocumentVersion from = documentVersionMapper.findByDocumentIdAndVersion(documentId, fromVersion);
        if (from == null) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "源版本不存在: " + fromVersion);
        }

        DocumentVersion to = documentVersionMapper.findByDocumentIdAndVersion(documentId, toVersion);
        if (to == null) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "目标版本不存在: " + toVersion);
        }

        // Determine if this is text content that can be diffed line-by-line
        boolean isTextContent = isTextContent(from.getContentType());

        if (isTextContent && from.getContent() != null && to.getContent() != null) {
            return buildTextDiff(fromVersion, toVersion, from.getContent(), to.getContent());
        } else {
            return buildMetadataDiff(fromVersion, toVersion, from, to);
        }
    }

    private static final Set<String> TEXT_CONTENT_TYPES = Set.of("markdown", "html", "rich_text", "text");

    private boolean isTextContent(String contentType) {
        return contentType != null && TEXT_CONTENT_TYPES.contains(contentType.toLowerCase());
    }

    private VersionDiffResult buildTextDiff(String fromVersion, String toVersion,
                                             String fromContent, String toContent) {
        String[] fromLines = splitLines(fromContent);
        String[] toLines = splitLines(toContent);

        // Compute LCS-based diff
        int[][] lcs = computeLcsTable(fromLines, toLines);
        List<VersionDiffResult.DiffChange> changes = new ArrayList<>();
        collectDiffChanges(lcs, fromLines, toLines, fromLines.length, toLines.length, changes);

        // Build summary
        int added = 0;
        int removed = 0;
        int modified = 0;
        for (VersionDiffResult.DiffChange change : changes) {
            switch (change.getType()) {
                case "ADDED" -> added++;
                case "REMOVED" -> removed++;
                case "MODIFIED" -> modified++;
            }
        }

        return VersionDiffResult.builder()
                .fromVersion(fromVersion)
                .toVersion(toVersion)
                .fromContent(fromContent)
                .toContent(toContent)
                .changes(changes)
                .textContent(true)
                .summary(VersionDiffResult.DiffSummary.builder()
                        .addedLines(added)
                        .removedLines(removed)
                        .modifiedLines(modified)
                        .build())
                .build();
    }

    private VersionDiffResult buildMetadataDiff(String fromVersion, String toVersion,
                                                 DocumentVersion from, DocumentVersion to) {
        List<VersionDiffResult.DiffChange> changes = new ArrayList<>();
        int lineNumber = 1;

        if (!equalsNullSafe(from.getTitle(), to.getTitle())) {
            changes.add(VersionDiffResult.DiffChange.builder()
                    .type("MODIFIED").lineNumber(lineNumber++)
                    .content("title: '" + nullSafe(from.getTitle()) + "' -> '" + nullSafe(to.getTitle()) + "'")
                    .build());
        }
        if (!equalsNullSafe(from.getContentType(), to.getContentType())) {
            changes.add(VersionDiffResult.DiffChange.builder()
                    .type("MODIFIED").lineNumber(lineNumber++)
                    .content("contentType: '" + nullSafe(from.getContentType()) + "' -> '" + nullSafe(to.getContentType()) + "'")
                    .build());
        }
        if (!equalsNullSafe(from.getFileSize(), to.getFileSize())) {
            changes.add(VersionDiffResult.DiffChange.builder()
                    .type("MODIFIED").lineNumber(lineNumber++)
                    .content("fileSize: " + nullSafe(from.getFileSize()) + " -> " + nullSafe(to.getFileSize()))
                    .build());
        }
        if (!equalsNullSafe(from.getContentHash(), to.getContentHash())) {
            changes.add(VersionDiffResult.DiffChange.builder()
                    .type("MODIFIED").lineNumber(lineNumber)
                    .content("contentHash: '" + nullSafe(from.getContentHash()) + "' -> '" + nullSafe(to.getContentHash()) + "'")
                    .build());
        }

        int modified = (int) changes.size();
        return VersionDiffResult.builder()
                .fromVersion(fromVersion)
                .toVersion(toVersion)
                .fromContent(from.getContent())
                .toContent(to.getContent())
                .changes(changes)
                .textContent(false)
                .summary(VersionDiffResult.DiffSummary.builder()
                        .addedLines(0)
                        .removedLines(0)
                        .modifiedLines(modified)
                        .build())
                .build();
    }

    private String[] splitLines(String content) {
        if (content == null || content.isEmpty()) {
            return new String[0];
        }
        // Split on line boundaries, keeping consistent with how diff is interpreted
        return content.split("\n", -1);
    }

    /**
     * Compute LCS dynamic programming table for two line arrays.
     */
    private int[][] computeLcsTable(String[] a, String[] b) {
        int m = a.length;
        int n = b.length;
        int[][] dp = new int[m + 1][n + 1];

        for (int i = 1; i <= m; i++) {
            for (int j = 1; j <= n; j++) {
                if (a[i - 1].equals(b[j - 1])) {
                    dp[i][j] = dp[i - 1][j - 1] + 1;
                } else {
                    dp[i][j] = Math.max(dp[i - 1][j], dp[i][j - 1]);
                }
            }
        }
        return dp;
    }

    /**
     * Walk the LCS table backwards to produce a list of diff changes.
     * Lines present in 'to' but not in the LCS are ADDED.
     * Lines present in 'from' but not in the LCS are REMOVED.
     */
    private void collectDiffChanges(int[][] lcs, String[] fromLines, String[] toLines,
                                     int i, int j, List<VersionDiffResult.DiffChange> changes) {
        // We track line numbers using position counters
        collectDiffChangesInternal(lcs, fromLines, toLines, i, j, changes, new int[]{fromLines.length, toLines.length});
    }

    private void collectDiffChangesInternal(int[][] lcs, String[] fromLines, String[] toLines,
                                             int i, int j, List<VersionDiffResult.DiffChange> changes,
                                             int[] pos) {
        while (i > 0 && j > 0) {
            if (fromLines[i - 1].equals(toLines[j - 1])) {
                i--;
                j--;
                pos[0]--;
                pos[1]--;
            } else if (lcs[i - 1][j] >= lcs[i][j - 1]) {
                // Line removed from 'from'
                i--;
                pos[0]--;
                changes.add(VersionDiffResult.DiffChange.builder()
                        .type("REMOVED")
                        .lineNumber(pos[0] + 1)
                        .content(fromLines[i])
                        .build());
            } else {
                // Line added in 'to'
                j--;
                pos[1]--;
                changes.add(VersionDiffResult.DiffChange.builder()
                        .type("ADDED")
                        .lineNumber(pos[1] + 1)
                        .content(toLines[j])
                        .build());
            }
        }
        // Remaining lines in 'from' are all removed
        while (i > 0) {
            i--;
            pos[0]--;
            changes.add(VersionDiffResult.DiffChange.builder()
                    .type("REMOVED")
                    .lineNumber(pos[0] + 1)
                    .content(fromLines[i])
                    .build());
        }
        // Remaining lines in 'to' are all added
        while (j > 0) {
            j--;
            pos[1]--;
            changes.add(VersionDiffResult.DiffChange.builder()
                    .type("ADDED")
                    .lineNumber(pos[1] + 1)
                    .content(toLines[j])
                    .build());
        }

        // Reverse to get chronological order
        java.util.Collections.reverse(changes);
    }

    private boolean equalsNullSafe(Object a, Object b) {
        if (a == null && b == null) return true;
        if (a == null || b == null) return false;
        return a.equals(b);
    }

    private String nullSafe(Object val) {
        return val != null ? val.toString() : "";
    }

    private String computeHash(String content) {
        if (content == null) {
            return "";
        }
        try {
            var digest = java.security.MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(content.getBytes(java.nio.charset.StandardCharsets.UTF_8));
            StringBuilder hex = new StringBuilder();
            for (byte b : hash) {
                hex.append(String.format("%02x", b));
            }
            return hex.toString();
        } catch (Exception e) {
            return "";
        }
    }
}
