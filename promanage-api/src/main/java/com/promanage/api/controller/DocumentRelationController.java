package com.promanage.api.controller;

import com.promanage.api.dto.request.CreateDocumentRelationRequest;
import com.promanage.api.dto.response.DocumentRelationResponse;
import com.promanage.api.dto.response.DocumentResponse;
import com.promanage.api.dto.response.DocumentUserSummary;
import com.promanage.common.domain.Result;
import com.promanage.common.domain.ResultCode;
import com.promanage.common.entity.User;
import com.promanage.common.exception.BusinessException;
import com.promanage.infrastructure.security.SecurityUtils;
import com.promanage.service.entity.Document;
import com.promanage.service.entity.DocumentRelation;
import com.promanage.service.service.IDocumentRelationService;
import com.promanage.service.service.IDocumentService;
import com.promanage.service.service.IUserService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.ArrayList;
import java.util.List;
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
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Slf4j
@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
@Tag(name = "文档关联", description = "文档关联关系管理")
public class DocumentRelationController {

    private final IDocumentService documentService;
    private final IDocumentRelationService documentRelationService;
    private final IUserService userService;

    @GetMapping("/documents/{documentId}/relations")
    @Operation(summary = "获取文档关联", description = "返回文档的显式关联关系和基于标签的推荐关联")
    @PreAuthorize("@permissionService.canAccessDocument(authentication.principal.id, #documentId) or hasRole('ADMIN')")
    public Result<List<DocumentRelationResponse>> listRelations(@PathVariable Long documentId,
                                                                @RequestParam(name = "limit", defaultValue = "10") Integer limit) {
        Long currentUserId = currentUserId();
        documentService.getById(documentId, currentUserId, false);
        List<DocumentRelationResponse> relations = new ArrayList<>();

        List<DocumentRelation> persisted = documentRelationService.findRelationsByDocumentId(documentId);
        for (DocumentRelation rel : persisted) {
            Long targetId = rel.getSourceDocumentId().equals(documentId)
                    ? rel.getTargetDocumentId() : rel.getSourceDocumentId();
            try {
                Document targetDoc = documentService.getById(targetId, currentUserId, false);
                User creator = rel.getCreatorId() != null ? userService.getById(rel.getCreatorId()) : null;
                DocumentUserSummary creatorSummary = null;
                if (creator != null) {
                    String displayName = creator.getRealName() != null && !creator.getRealName().isBlank()
                            ? creator.getRealName() : creator.getUsername();
                    creatorSummary = DocumentUserSummary.builder()
                            .id(creator.getId())
                            .username(creator.getUsername())
                            .displayName(displayName)
                            .avatar(creator.getAvatar())
                            .build();
                }
                relations.add(DocumentRelationResponse.builder()
                        .id(rel.getId())
                        .targetDocument(DocumentResponse.fromEntity(targetDoc))
                        .relationType(rel.getRelationType())
                        .description(rel.getDescription())
                        .createdBy(creatorSummary)
                        .createdAt(rel.getCreateTime())
                        .build());
            } catch (Exception e) {
                log.warn("构建关联文档响应失败, relationId={}, targetId={}", rel.getId(), targetId, e);
            }
        }

        Set<Long> alreadyListed = persisted.stream()
                .map(r -> r.getSourceDocumentId().equals(documentId) ? r.getTargetDocumentId() : r.getSourceDocumentId())
                .collect(Collectors.toSet());
        documentRelationService.findRelatedByTags(documentId, Math.max(1, limit)).stream()
                .filter(related -> !alreadyListed.contains(related.getDocument().getId()))
                .limit(Math.max(0, limit - relations.size()))
                .forEach(related -> {
                    com.promanage.service.dto.response.RelatedDocumentDTO.RecommendationReason reason =
                            related.getRecommendationReason();
                    DocumentRelationResponse.RecommendationReason responseReason = null;
                    if (reason != null) {
                        responseReason = DocumentRelationResponse.RecommendationReason.builder()
                                .algorithm(reason.getAlgorithm())
                                .matchedSignals(reason.getMatchedSignals())
                                .confidenceScore(reason.getConfidenceScore())
                                .build();
                    }
                    relations.add(DocumentRelationResponse.builder()
                            .targetDocument(DocumentResponse.fromEntity(related.getDocument()))
                            .relationType("RELATED")
                            .description("基于共享标签推荐")
                            .recommendationReason(responseReason)
                            .build());
                });

        return Result.success(relations);
    }

    @PostMapping("/documents/{documentId}/relations")
    @Operation(summary = "创建文档关联", description = "创建并持久化文档之间的显式关联关系")
    @PreAuthorize("@permissionService.canAccessDocument(authentication.principal.id, #documentId) or hasRole('ADMIN')")
    public ResponseEntity<Result<DocumentRelationResponse>> createRelation(@PathVariable Long documentId,
                                                                           @Valid @RequestBody CreateDocumentRelationRequest request) {
        Long currentUserId = currentUserId();
        documentService.getById(documentId, currentUserId, false);
        Document target = documentService.getById(request.getTargetDocumentId(), currentUserId, false);

        DocumentRelation persisted = documentRelationService.createRelation(
                documentId, request.getTargetDocumentId(),
                request.getRelationType(), request.getDescription(), currentUserId);

        User creator = userService.getById(currentUserId);
        DocumentUserSummary creatorSummary = null;
        if (creator != null) {
            String displayName = creator.getRealName() != null && !creator.getRealName().isBlank()
                    ? creator.getRealName() : creator.getUsername();
            creatorSummary = DocumentUserSummary.builder()
                    .id(creator.getId())
                    .username(creator.getUsername())
                    .displayName(displayName)
                    .avatar(creator.getAvatar())
                    .build();
        }

        DocumentRelationResponse relation = DocumentRelationResponse.builder()
                .id(persisted.getId())
                .targetDocument(DocumentResponse.fromEntity(target))
                .relationType(persisted.getRelationType())
                .description(persisted.getDescription())
                .createdBy(creatorSummary)
                .createdAt(persisted.getCreateTime())
                .build();
        return ResponseEntity.status(HttpStatus.CREATED).body(Result.success(relation));
    }

    @DeleteMapping("/documents/{documentId}/relations/{relationId}")
    @Operation(summary = "删除文档关联", description = "删除指定的文档关联关系")
    @PreAuthorize("@permissionService.canAccessDocument(authentication.principal.id, #documentId) or hasRole('ADMIN')")
    public ResponseEntity<Result<Void>> deleteRelation(@PathVariable Long documentId,
                                                        @PathVariable Long relationId) {
        Long currentUserId = currentUserId();
        documentService.getById(documentId, currentUserId, false);

        List<DocumentRelation> relations = documentRelationService.findRelationsByDocumentId(documentId);
        DocumentRelation target = relations.stream()
                .filter(r -> r.getId().equals(relationId))
                .findFirst()
                .orElseThrow(() -> new BusinessException(ResultCode.NOT_FOUND, "关联关系不存在"));

        documentRelationService.deleteRelation(
                target.getSourceDocumentId(), target.getTargetDocumentId(),
                target.getRelationType(), currentUserId);

        log.info("删除文档关联成功, documentId={}, relationId={}", documentId, relationId);
        return ResponseEntity.ok(Result.success());
    }

    private Long currentUserId() {
        return SecurityUtils.getCurrentUserId()
                .orElseThrow(() -> new AuthenticationCredentialsNotFoundException("用户未登录"));
    }
}
