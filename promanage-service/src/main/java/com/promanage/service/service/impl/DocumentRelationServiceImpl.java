package com.promanage.service.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.promanage.service.entity.Document;
import com.promanage.service.entity.DocumentRelation;
import com.promanage.service.mapper.DocumentMapper;
import com.promanage.service.mapper.DocumentRelationMapper;
import com.promanage.service.mapper.DocumentTagMapper;
import com.promanage.service.service.IDocumentRelationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.*;

@Slf4j
@Service
@RequiredArgsConstructor
public class DocumentRelationServiceImpl implements IDocumentRelationService {

    private static final Set<String> VALID_RELATION_TYPES = Set.of("REFERENCES", "DEPENDS_ON", "RELATED_TO");

    private final DocumentTagMapper documentTagMapper;
    private final DocumentMapper documentMapper;
    private final DocumentRelationMapper documentRelationMapper;

    @Override
    public List<Document> findRelatedByTags(Long documentId, int limit) {
        try {
            List<Long> tagIds = documentTagMapper.findTagIdsByDocumentId(documentId);
            if (tagIds == null || tagIds.isEmpty()) return List.of();

            // gather doc ids sharing any tag
            Set<Long> relatedDocIds = new HashSet<>();
            for (Long tagId : tagIds) {
                List<Long> docIds = documentTagMapper.findDocumentIdsByTagId(tagId);
                if (docIds != null) relatedDocIds.addAll(docIds);
            }
            relatedDocIds.remove(documentId);
            if (relatedDocIds.isEmpty()) return List.of();

            // fetch limited documents ordered by update time desc, filter deleted
            LambdaQueryWrapper<Document> wrapper = new LambdaQueryWrapper<>();
            wrapper.in(Document::getId, relatedDocIds)
                   .eq(Document::getDeleted, false)
                   .orderByDesc(Document::getUpdateTime)
                   .last("LIMIT " + Math.max(1, limit));
            return documentMapper.selectList(wrapper);
        } catch (Exception e) {
            log.warn("查找关联文档失败, documentId={}", documentId, e);
            return List.of();
        }
    }

    @Override
    public DocumentRelation createRelation(Long sourceDocumentId, Long targetDocumentId,
                                           String relationType, String description, Long creatorId) {
        Objects.requireNonNull(sourceDocumentId, "源文档ID不能为空");
        Objects.requireNonNull(targetDocumentId, "目标文档ID不能为空");
        Objects.requireNonNull(relationType, "关联类型不能为空");
        Objects.requireNonNull(creatorId, "创建人ID不能为空");

        if (sourceDocumentId.equals(targetDocumentId)) {
            throw new IllegalArgumentException("不能创建文档与自身的关联关系");
        }

        String normalizedType = relationType.trim().toUpperCase();
        if (!VALID_RELATION_TYPES.contains(normalizedType)) {
            throw new IllegalArgumentException("无效的关联类型: " + relationType +
                    ", 有效类型为: REFERENCES, DEPENDS_ON, RELATED_TO");
        }

        // Check for duplicate
        if (documentRelationMapper.existsRelation(sourceDocumentId, targetDocumentId, normalizedType)) {
            throw new IllegalStateException("文档 " + sourceDocumentId + " 与 " + targetDocumentId +
                    " 之间已存在 " + normalizedType + " 类型的关联关系");
        }

        DocumentRelation relation = new DocumentRelation();
        relation.setSourceDocumentId(sourceDocumentId);
        relation.setTargetDocumentId(targetDocumentId);
        relation.setRelationType(normalizedType);
        relation.setDescription(description);
        relation.setCreatorId(creatorId);
        relation.setDeleted(false);

        documentRelationMapper.insert(relation);
        log.info("创建文档关联关系成功, id={}, source={}, target={}, type={}",
                relation.getId(), sourceDocumentId, targetDocumentId, normalizedType);
        return relation;
    }

    @Override
    public List<DocumentRelation> findRelationsByDocumentId(Long documentId) {
        Objects.requireNonNull(documentId, "文档ID不能为空");
        return documentRelationMapper.findByDocumentId(documentId);
    }

    @Override
    public boolean deleteRelation(Long sourceDocumentId, Long targetDocumentId,
                                  String relationType, Long deletedBy) {
        Objects.requireNonNull(sourceDocumentId, "源文档ID不能为空");
        Objects.requireNonNull(targetDocumentId, "目标文档ID不能为空");
        Objects.requireNonNull(relationType, "关联类型不能为空");

        String normalizedType = relationType.trim().toUpperCase();
        int rows = documentRelationMapper.softDeleteRelation(
                sourceDocumentId, targetDocumentId, normalizedType, deletedBy);
        if (rows > 0) {
            log.info("删除文档关联关系成功, source={}, target={}, type={}",
                    sourceDocumentId, targetDocumentId, normalizedType);
            return true;
        }
        log.warn("文档关联关系不存在, source={}, target={}, type={}",
                sourceDocumentId, targetDocumentId, normalizedType);
        return false;
    }
}
