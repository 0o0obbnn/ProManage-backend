package com.promanage.api.controller;

import com.promanage.common.domain.Result;
import com.promanage.common.domain.ResultCode;
import com.promanage.common.exception.BusinessException;
import com.promanage.infrastructure.security.SecurityUtils;
import com.promanage.service.entity.Comment;
import com.promanage.service.IDocumentCommentService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.authentication.AuthenticationCredentialsNotFoundException;
import org.springframework.web.bind.annotation.*;

@Slf4j
@RestController
@RequestMapping("/api/v1")
@Tag(name = "文档评论", description = "提供文档评论的查询、创建、删除接口")
@RequiredArgsConstructor
public class DocumentCommentController {

    private static final String DOCUMENT_ENTITY_TYPE = "DOCUMENT";
    private final IDocumentCommentService documentCommentService;

    @GetMapping("/documents/{documentId}/comments")
    @Operation(summary = "获取文档评论", description = "获取文档评论列表，联调阶段缺失数据时返回空列表")
    @PreAuthorize("isAuthenticated()")
    public Result<List<Map<String, Object>>> getDocumentComments(@PathVariable Long documentId) {
        log.info("获取文档评论请求, documentId={}", documentId);
        try {
            // 当前仓库尚未补齐文档评论查询链路，联调阶段稳定返回空集合，避免前端阻塞。
            return Result.success(Collections.emptyList());
        } catch (Exception ex) {
            log.warn("获取文档评论降级为空列表, documentId={}, err={}", documentId, ex.getMessage());
            return Result.success(Collections.emptyList());
        }
    }

    @PostMapping("/documents/{documentId}/comments")
    @Operation(summary = "新增文档评论（兼容路径）", description = "兼容前端历史路径，新增文档评论")
    @PreAuthorize("isAuthenticated()")
    public Result<Map<String, Object>> addDocumentComment(@PathVariable Long documentId,
                                                          @RequestBody(required = false) Map<String, Object> payload) {
        Long currentUserId = currentUserId();
        String content = payload == null ? "" : String.valueOf(payload.getOrDefault("content", ""));

        Comment comment = documentCommentService.addComment(documentId, content, currentUserId);

        return Result.success(Map.of(
                "id", comment.getId(),
                "documentId", documentId,
                "content", content
        ));
    }

    @DeleteMapping("/documents/{documentId}/comments/{commentId}")
    @Operation(summary = "删除文档评论（兼容路径）")
    @PreAuthorize("isAuthenticated()")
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

    private Long currentUserId() {
        return SecurityUtils.getCurrentUserId()
                .orElseThrow(() -> new AuthenticationCredentialsNotFoundException("用户未登录"));
    }
}
