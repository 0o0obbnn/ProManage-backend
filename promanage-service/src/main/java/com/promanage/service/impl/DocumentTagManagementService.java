package com.promanage.service.impl;

import com.promanage.service.entity.Tag;
import com.promanage.service.IDocumentTagService;
import com.promanage.service.ITagService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.collections4.CollectionUtils;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * 文档标签管理服务。
 * <p>
 * 负责文档标签的管理和同步，包括：
 * <ul>
 *   <li>同步文档标签</li>
 *   <li>确保标签存在</li>
 *   <li>标签名称规范化</li>
 * </ul>
 * </p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class DocumentTagManagementService {

    private final IDocumentTagService documentTagService;
    private final ITagService tagService;

    /**
     * 同步文档标签
     *
     * @param documentId 文档ID
     * @param tagNames 标签名称列表
     * @param projectId 项目ID（用于权限验证）
     * @param userId 用户ID（用于审计）
     */
    public void syncDocumentTags(final Long documentId, final List<String> tagNames, Long projectId, Long userId) {
        if (documentId == null) {
            return;
        }

        if (CollectionUtils.isEmpty(tagNames)) {
            documentTagService.setDocumentTags(documentId, List.of());
            return;
        }

        final List<String> normalizedNames = normalizeTagNames(tagNames);

        if (normalizedNames.isEmpty()) {
            documentTagService.setDocumentTags(documentId, List.of());
            return;
        }

        final List<Tag> tags = tagService.ensureTagsExist(normalizedNames);
        final List<Long> tagIds = tags.stream()
                .map(Tag::getId)
                .filter(Objects::nonNull)
                .collect(Collectors.toList());

        documentTagService.setDocumentTags(documentId, tagIds);
        log.info("同步文档标签成功, documentId={}, tagCount={}", documentId, tagIds.size());
    }

    /**
     * 规范化标签名称
     * 去除空白、过滤空值、去重
     */
    private List<String> normalizeTagNames(final List<String> tagNames) {
        return tagNames.stream()
                .map(StringUtils::trimToNull)
                .filter(Objects::nonNull)
                .distinct()
                .collect(Collectors.toList());
    }

    /**
     * 为文档添加标签
     */
    public void addTagsToDocument(final Long documentId, final List<String> tagNames, Long projectId, Long userId) {
        if (documentId == null || CollectionUtils.isEmpty(tagNames)) {
            return;
        }

        final List<String> normalizedNames = normalizeTagNames(tagNames);
        if (normalizedNames.isEmpty()) {
            return;
        }

        final List<Tag> tags = tagService.ensureTagsExist(normalizedNames);
        final List<Long> tagIds = tags.stream()
                .map(Tag::getId)
                .filter(Objects::nonNull)
                .collect(Collectors.toList());

        // 获取现有标签ID
        final List<Long> existingTagIds = documentTagService.getDocumentTagIds(documentId);

        // 添加新标签（不覆盖现有标签）
        final List<Long> newTagIds = tagIds.stream()
                .filter(tagId -> !existingTagIds.contains(tagId))
                .collect(Collectors.toList());

        if (!newTagIds.isEmpty()) {
            existingTagIds.addAll(newTagIds);
            documentTagService.setDocumentTags(documentId, existingTagIds);
            log.info("为文档添加标签成功, documentId={}, addedCount={}", documentId, newTagIds.size());
        }
    }

    /**
     * 从文档移除标签
     */
    public void removeTagsFromDocument(final Long documentId, final List<Long> tagIds, Long userId) {
        if (documentId == null || CollectionUtils.isEmpty(tagIds)) {
            return;
        }

                final List<Long> existingTagIds = documentTagService.getDocumentTagIds(documentId);
        final List<Long> remainingTagIds = existingTagIds.stream()
                .filter(id -> !tagIds.contains(id))
                .collect(Collectors.toList());
        documentTagService.setDocumentTags(documentId, remainingTagIds);
        log.info("从文档移除标签成功, documentId={}, removedCount={}", documentId, tagIds.size());
    }

    /**
     * 清除文档的所有标签
     */
    public void clearDocumentTags(final Long documentId, Long userId) {
        if (documentId == null) {
            return;
        }

        documentTagService.setDocumentTags(documentId, List.of());
        log.info("清除文档标签成功, documentId={}", documentId);
    }
}
