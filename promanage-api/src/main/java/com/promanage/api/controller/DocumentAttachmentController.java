package com.promanage.api.controller;

import com.promanage.api.dto.response.DocumentAttachmentResponse;
import com.promanage.common.domain.Result;
import com.promanage.common.domain.ResultCode;
import com.promanage.common.exception.BusinessException;
import com.promanage.infrastructure.security.SecurityUtils;
import com.promanage.service.entity.DocumentAnchor;
import com.promanage.service.entity.DocumentAttachment;
import com.promanage.service.IDocumentAnchorService;
import com.promanage.service.IDocumentAttachmentService;
import com.promanage.service.IDocumentService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.authentication.AuthenticationCredentialsNotFoundException;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@Slf4j
@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
@Tag(name = "文档附件与锚点", description = "文档附件上传下载与锚点管理")
public class DocumentAttachmentController {

    private final IDocumentService documentService;
    private final IDocumentAttachmentService documentAttachmentService;
    private final IDocumentAnchorService documentAnchorService;

    @GetMapping("/documents/{documentId}/attachments")
    @Operation(summary = "获取文档附件列表", description = "获取指定文档的所有附件")
    @PreAuthorize("@permissionService.canAccessDocument(authentication.principal.id, #documentId) or hasRole('SUPER_ADMIN')")
    public Result<List<DocumentAttachmentResponse>> listAttachments(@PathVariable final Long documentId) {
        log.info("获取文档附件列表请求, documentId={}", documentId);
        final Long currentUserId = currentUserId();
        documentService.getById(documentId, currentUserId, false);

        final List<DocumentAttachment> attachments = documentAttachmentService.listAttachments(documentId);
        final List<DocumentAttachmentResponse> responses = attachments.stream()
                .map(this::toAttachmentResponse)
                .collect(Collectors.toList());

        log.info("获取文档附件列表成功, documentId={}, count={}", documentId, responses.size());
        return Result.success(responses);
    }

    @PostMapping("/documents/{documentId}/attachments")
    @Operation(summary = "上传文档附件", description = "为指定文档上传附件文件")
    @PreAuthorize("@permissionService.canAccessDocument(authentication.principal.id, #documentId) or hasRole('SUPER_ADMIN')")
    public ResponseEntity<Result<DocumentAttachmentResponse>> uploadAttachment(
            @PathVariable final Long documentId,
            @RequestParam("file") final MultipartFile file) {
        log.info("上传文档附件请求, documentId={}, fileName={}", documentId, file.getOriginalFilename());

        final Long currentUserId = currentUserId();
        documentService.getById(documentId, currentUserId, false);

        final DocumentAttachment attachment = documentAttachmentService.uploadAttachment(documentId, file, currentUserId);
        final DocumentAttachmentResponse response = toAttachmentResponse(attachment);

        log.info("上传文档附件成功, documentId={}, attachmentId={}", documentId, attachment.getId());
        return ResponseEntity.status(HttpStatus.CREATED).body(Result.success(response));
    }

    @GetMapping("/documents/{documentId}/anchors")
    @Operation(summary = "获取文档锚点列表", description = "获取指定文档的所有标题锚点，用于深链接定位")
    @PreAuthorize("@permissionService.canAccessDocument(authentication.principal.id, #documentId) or hasRole('SUPER_ADMIN')")
    public Result<List<DocumentAnchor>> listAnchors(@PathVariable final Long documentId) {
        log.info("获取文档锚点列表请求, documentId={}", documentId);

        final Long currentUserId = currentUserId();
        documentService.getById(documentId, currentUserId, false);

        final List<DocumentAnchor> anchors = documentAnchorService.listAnchors(documentId);

        log.info("获取文档锚点列表成功, documentId={}, count={}", documentId, anchors.size());
        return Result.success(anchors);
    }

    @GetMapping("/documents/{documentId}/anchors/{anchorKey}")
    @Operation(summary = "获取文档单个锚点", description = "根据锚点键获取指定文档的锚点信息")
    @PreAuthorize("@permissionService.canAccessDocument(authentication.principal.id, #documentId) or hasRole('SUPER_ADMIN')")
    public Result<DocumentAnchor> getAnchor(@PathVariable final Long documentId,
                                             @PathVariable final String anchorKey) {
        log.info("获取文档锚点请求, documentId={}, anchorKey={}", documentId, anchorKey);

        final Long currentUserId = currentUserId();
        documentService.getById(documentId, currentUserId, false);

        final DocumentAnchor anchor = documentAnchorService.getAnchor(documentId, anchorKey);
        if (anchor == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "锚点不存在: " + anchorKey);
        }

        log.info("获取文档锚点成功, documentId={}, anchorKey={}", documentId, anchorKey);
        return Result.success(anchor);
    }

    private DocumentAttachmentResponse toAttachmentResponse(final DocumentAttachment attachment) {
        return DocumentAttachmentResponse.builder()
                .id(attachment.getId())
                .filename(attachment.getFileName())
                .originalName(attachment.getFileName())
                .url(attachment.getFilePath())
                .fileSize(attachment.getFileSize())
                .contentType(attachment.getMimeType())
                .uploadedAt(attachment.getCreateTime())
                .build();
    }

    private Long currentUserId() {
        return SecurityUtils.getCurrentUserId()
                .orElseThrow(() -> new AuthenticationCredentialsNotFoundException("用户未登录"));
    }
}
