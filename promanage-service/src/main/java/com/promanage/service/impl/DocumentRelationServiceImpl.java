package com.promanage.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.promanage.service.dto.response.RelatedDocumentDTO;
import com.promanage.service.entity.Document;
import com.promanage.service.entity.DocumentRelation;
import com.promanage.service.mapper.DocumentMapper;
import com.promanage.service.mapper.DocumentRelationMapper;
import com.promanage.service.mapper.DocumentTagMapper;
import com.promanage.service.IDocumentRelationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

@Slf4j
@Service
@RequiredArgsConstructor
public class DocumentRelationServiceImpl implements IDocumentRelationService {

    private static final Set<String> VALID_RELATION_TYPES = Set.of("REFERENCES", "DEPENDS_ON", "RELATED_TO");

    private final DocumentTagMapper documentTagMapper;
    private final DocumentMapper documentMapper;
    private final DocumentRelationMapper documentRelationMapper;

    @Override
    public List<RelatedDocumentDTO> findRelatedByTags(Long documentId, int limit) {
        try {
            List<Long> tagIds = documentTagMapper.findTagIdsByDocumentId(documentId);
            if (tagIds == null || tagIds.isEmpty()) {
                return List.of();
            }

            Map<Long, Integer> docTagOverlapCount = new HashMap<>();
            for (Long tagId : tagIds) {
                List<Long> docIds = documentTagMapper.findDocumentIdsByTagId(tagId);
                if (docIds != null) {
                    for (Long docId : docIds) {
                        if (!documentId.equals(docId)) {
                            docTagOverlapCount.merge(docId, 1, Integer::sum);
                        }
                    }
                }
            }
            if (docTagOverlapCount.isEmpty()) {
                return List.of();
            }

            Set<Long> relatedDocIds = docTagOverlapCount.keySet();

            LambdaQueryWrapper<Document> wrapper = new LambdaQueryWrapper<>();
            wrapper.in(Document::getId, relatedDocIds)
                   .eq(Document::getDeleted, false)
                   .orderByDesc(Document::getUpdateTime)
                   .last("LIMIT " + Math.max(1, limit));
            List<Document> documents = documentMapper.selectList(wrapper);

            int totalTags = tagIds.size();
            List<RelatedDocumentDTO> result = new ArrayList<>();
            for (Document doc : documents) {
                int overlap = docTagOverlapCount.getOrDefault(doc.getId(), 0);
                double confidence = totalTags > 0 ? (double) overlap / totalTags : 0.0;

                List<String> matchedSignals = new ArrayList<>();
                for (Long tagId : tagIds) {
                    List<Long> docsForTag = documentTagMapper.findDocumentIdsByTagId(tagId);
                    if (docsForTag != null && docsForTag.contains(doc.getId())) {
                        matchedSignals.add("tag:" + tagId);
                    }
                }

                RelatedDocumentDTO.RecommendationReason reason = RelatedDocumentDTO.RecommendationReason.builder()
                        .algorithm("tag_overlap")
                        .matchedSignals(matchedSignals)
                        .confidenceScore(Math.round(confidence * 100.0) / 100.0)
                        .build();

                result.add(RelatedDocumentDTO.builder()
                        .document(doc)
                        .recommendationReason(reason)
                        .build());
            }
            return result;
        } catch (Exception e) {
            log.warn("查找关联文档失败, documentId={}, error={}", documentId, e.getMessage());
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
        relation.setSourceDocId(sourceDocumentId);
        relation.setTargetType("DOCUMENT"); // V2: target_type 区分 DOCUMENT/TASK/CHANGE/TEST_CASE
        relation.setTargetId(targetDocumentId);
        relation.setRelationType(normalizedType);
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
