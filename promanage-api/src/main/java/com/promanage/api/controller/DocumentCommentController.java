package com.promanage.api.controller;

import com.promanage.common.domain.Result;
import com.promanage.common.domain.ResultCode;
import com.promanage.common.exception.BusinessException;
import com.promanage.infrastructure.security.SecurityUtils;
import com.promanage.service.entity.Comment;
import com.promanage.service.IDocumentCommentService;
import com.promanage.service.IPermissionService;
import com.promanage.service.IUserService;
import com.promanage.common.entity.User;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.authentication.AuthenticationCredentialsNotFoundException;
import org.springframework.web.bind.annotation.*;

@Slf4j
@RestController
@RequestMapping("/api/v1")
@Tag(name = "文档评论", description = "提供文档评论（含批注建议）的查询、创建、删除、采纳、撤销接口")
@RequiredArgsConstructor
public class DocumentCommentController {

    private static final String DOCUMENT_ENTITY_TYPE = "DOCUMENT";
    private final IDocumentCommentService documentCommentService;
    private final IUserService userService;
    private final IPermissionService permissionService;

    // ─── 评论列表 ──────────────────────────────────────────────────────────────

    @GetMapping("/documents/{documentId}/comments")
    @Operation(summary = "获取文档评论", description = "获取文档评论列表（含批注建议）")
    @PreAuthorize("@permissionService.canAccessDocument(authentication.principal.id, #documentId) or hasRole('SUPER_ADMIN')")
    public Result<List<Map<String, Object>>> getDocumentComments(@PathVariable Long documentId) {
        log.info("获取文档评论请求, documentId={}", documentId);
        try {
            List<Comment> comments = documentCommentService.getCommentsByDocumentId(documentId);
            List<Map<String, Object>> result = comments.stream().map(c -> {
                Map<String, Object> map = new java.util.HashMap<>();
                map.put("id", c.getId());
                map.put("documentId", c.getEntityId());
                map.put("content", c.getContent());
                map.put("parentId", c.getParentCommentId());
                map.put("commentType", c.getCommentType() != null ? c.getCommentType() : "NORMAL");
                map.put("originalText", c.getOriginalText());
                map.put("suggestedText", c.getSuggestedText());
                map.put("annotationAnchor", c.getAnnotationAnchor());
                map.put("status", c.getStatus() != null ? c.getStatus() : "PENDING");
                map.put("createdAt", c.getCreatedAt() != null ? c.getCreatedAt().toString() : null);
                map.put("updatedAt", c.getUpdatedAt() != null ? c.getUpdatedAt().toString() : null);

                if (c.getAuthorId() != null) {
                    try {
                        User user = userService.getById(c.getAuthorId());
                        if (user != null) {
                            map.put("author", Map.of(
                                "id", user.getId(),
                                "name", user.getRealName() != null ? user.getRealName() : user.getUsername(),
                                "avatar", user.getAvatar() != null ? user.getAvatar() : ""
                            ));
                            map.put("authorId", user.getId());
                            map.put("authorName", user.getRealName() != null ? user.getRealName() : user.getUsername());
                            map.put("authorAvatar", user.getAvatar() != null ? user.getAvatar() : "");
                        }
                    } catch (Exception e) {
                        log.warn("获取评论作者信息失败, authorId={}, err={}", c.getAuthorId(), e.getMessage());
                    }
                }

                return map;
            }).collect(Collectors.toList());

            return Result.success(result);
        } catch (Exception ex) {
            log.error("获取文档评论异常, documentId={}", documentId, ex);
            return Result.success(Collections.emptyList());
        }
    }

    // ─── 新增评论 / 批注 ────────────────────────────────────────────────────────

    @PostMapping("/documents/{documentId}/comments")
    @Operation(summary = "新增文档评论或批注建议",
               description = "commentType=NORMAL 时为普通评论；commentType=SUGGESTION 时为批注建议，需同时提供 originalText、suggestedText")
    @PreAuthorize("@permissionService.canAccessDocument(authentication.principal.id, #documentId) or hasRole('SUPER_ADMIN')")
    public Result<Map<String, Object>> addDocumentComment(
            @PathVariable Long documentId,
            @RequestBody(required = false) Map<String, Object> payload) {

        Long currentUserId = currentUserId();
        if (payload == null) payload = Collections.emptyMap();

        String content = String.valueOf(payload.getOrDefault("content", ""));
        String commentType = String.valueOf(payload.getOrDefault("commentType", "NORMAL"));

        Comment comment;
        if ("SUGGESTION".equalsIgnoreCase(commentType)) {
            String originalText = payload.get("originalText") != null ? String.valueOf(payload.get("originalText")) : null;
            String suggestedText = payload.get("suggestedText") != null ? String.valueOf(payload.get("suggestedText")) : null;
            String annotationAnchor = payload.get("annotationAnchor") != null ? String.valueOf(payload.get("annotationAnchor")) : null;

            if (originalText == null || suggestedText == null) {
                throw new BusinessException(ResultCode.PARAM_ERROR, "批注建议必须提供 originalText 和 suggestedText");
            }
            comment = documentCommentService.addAnnotation(documentId, content, currentUserId,
                    originalText, suggestedText, annotationAnchor);
        } else {
            comment = documentCommentService.addComment(documentId, content, currentUserId);
        }

        return Result.success(buildCommentMap(comment, documentId));
    }

    // ─── 采纳批注 ──────────────────────────────────────────────────────────────

    @PostMapping("/comments/{commentId}/accept")
    @Operation(summary = "采纳批注建议",
               description = "将文档中 originalText 自动替换为 suggestedText，并自动创建新版本记录")
    @PreAuthorize("hasAuthority('document:update')")
    public Result<Map<String, Object>> acceptAnnotation(@PathVariable Long commentId) {
        Long currentUserId = currentUserId();
        // 权限校验：确认用户可访问评论所属文档（ADMIN 放行）
        if (!SecurityUtils.isAdmin()) {
            Comment existing = documentCommentService.getCommentById(commentId);
            Long documentId = existing != null ? existing.getEntityId() : null;
            if (documentId == null || !permissionService.canAccessDocument(currentUserId, documentId)) {
                throw new BusinessException(ResultCode.FORBIDDEN, "无权操作此文档评论");
            }
        }
        Comment comment = documentCommentService.acceptAnnotation(commentId, currentUserId);
        return Result.success(buildCommentMap(comment, comment.getEntityId()));
    }

    // ─── 撤销采纳 ──────────────────────────────────────────────────────────────

    @PostMapping("/comments/{commentId}/undo-accept")
    @Operation(summary = "撤销批注采纳",
               description = "将已采纳的批注回滚，文档内容还原，并将批注状态重置为 PENDING")
    @PreAuthorize("hasAuthority('document:update')")
    public Result<Map<String, Object>> undoAcceptAnnotation(@PathVariable Long commentId) {
        Long currentUserId = currentUserId();
        // 权限校验：确认用户可访问评论所属文档（ADMIN 放行）
        if (!SecurityUtils.isAdmin()) {
            Comment existing = documentCommentService.getCommentById(commentId);
            Long documentId = existing != null ? existing.getEntityId() : null;
            if (documentId == null || !permissionService.canAccessDocument(currentUserId, documentId)) {
                throw new BusinessException(ResultCode.FORBIDDEN, "无权操作此文档评论");
            }
        }
        Comment comment = documentCommentService.undoAcceptAnnotation(commentId, currentUserId);
        return Result.success(buildCommentMap(comment, comment.getEntityId()));
    }

    // ─── 删除评论 ──────────────────────────────────────────────────────────────

    @DeleteMapping("/documents/{documentId}/comments/{commentId}")
    @Operation(summary = "删除文档评论（兼容路径）")
    @PreAuthorize("@permissionService.canAccessDocument(authentication.principal.id, #documentId) or hasRole('SUPER_ADMIN')")
    public Result<Map<String, Object>> deleteDocumentComment(@PathVariable Long documentId,
                                                             @PathVariable Long commentId) {
        Long userId = currentUserId();
        Comment comment = documentCommentService.getCommentById(commentId);
        if (comment == null
                || !DOCUMENT_ENTITY_TYPE.equals(comment.getEntityType())
                || !Objects.equals(documentId, comment.getEntityId())) {
            throw new BusinessException(ResultCode.NOT_FOUND, "评论不存在");
        }
        documentCommentService.deleteComment(commentId, userId);
        return Result.success(Map.of("success", true, "documentId", documentId, "commentId", commentId));
    }

    // ─── Private Helpers ───────────────────────────────────────────────────────

    private Long currentUserId() {
        return SecurityUtils.getCurrentUserId()
                .orElseThrow(() -> new AuthenticationCredentialsNotFoundException("用户未登录"));
    }

    private Map<String, Object> buildCommentMap(Comment comment, Long documentId) {
        Map<String, Object> map = new java.util.HashMap<>();
        map.put("id", comment.getId());
        map.put("documentId", documentId);
        map.put("content", comment.getContent());
        map.put("commentType", comment.getCommentType() != null ? comment.getCommentType() : "NORMAL");
        map.put("originalText", comment.getOriginalText());
        map.put("suggestedText", comment.getSuggestedText());
        map.put("annotationAnchor", comment.getAnnotationAnchor());
        map.put("status", comment.getStatus() != null ? comment.getStatus() : "PENDING");
        map.put("authorId", comment.getAuthorId());
        map.put("createdAt", comment.getCreatedAt() != null ? comment.getCreatedAt().toString() : null);
        return map;
    }
}
