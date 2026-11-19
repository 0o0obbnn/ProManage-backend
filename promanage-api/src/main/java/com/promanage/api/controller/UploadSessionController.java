package com.promanage.api.controller;

import com.promanage.api.dto.response.UploadSessionResponse;
import com.promanage.common.domain.Result;
import com.promanage.infrastructure.security.SecurityUtils;
import com.promanage.service.dto.request.StartUploadSessionRequest;
import com.promanage.service.IDocumentUploadSessionService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.authentication.AuthenticationCredentialsNotFoundException;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

/**
 * 上传会话控制器
 * <p>
 * 提供可恢复分片上传的API接口
 * </p>
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/documents/upload-sessions")
@Tag(name = "上传会话", description = "提供可恢复分片上传的会话管理接口")
@RequiredArgsConstructor
public class UploadSessionController {

    private final IDocumentUploadSessionService uploadSessionService;

    @PostMapping
    @Operation(summary = "开始上传会话", description = "创建一个新的分片上传会话")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<Result<UploadSessionResponse>> startSession(
            @Valid @RequestBody final StartUploadSessionRequest request) {
        log.info("开始上传会话请求, projectId={}, fileName={}", request.getProjectId(), request.getFileName());

        final Long currentUserId = currentUserId();
        final com.promanage.service.dto.response.UploadSessionResponse response = uploadSessionService.startSession(request, currentUserId);

        log.info("上传会话创建成功, sessionId={}", response.getSessionId());
        return ResponseEntity.status(HttpStatus.CREATED).body(Result.success(toApiResponse(response)));
    }

    @PostMapping("/{sessionId}/chunks")
    @Operation(summary = "上传分块", description = "上传一个分块到指定会话")
    @PreAuthorize("isAuthenticated()")
    public Result<UploadSessionResponse> appendChunk(
            @PathVariable final String sessionId,
            @RequestParam("file") final MultipartFile file,
            @RequestParam("chunkIndex") final int chunkIndex) throws java.io.IOException {
        log.info("上传分块请求, sessionId={}, chunkIndex={}, size={}",
                sessionId, chunkIndex, file.getSize());

        final Long currentUserId = currentUserId();
        final byte[] chunkData = file.getBytes();
        final com.promanage.service.dto.response.UploadSessionResponse response = uploadSessionService.appendChunk(sessionId, chunkData, chunkIndex, currentUserId);

        log.info("分块上传成功, sessionId={}, chunkIndex={}", sessionId, chunkIndex);
        return Result.success(toApiResponse(response));
    }

    @PostMapping("/{sessionId}/complete")
    @Operation(summary = "完成上传会话", description = "组装所有分块并创建文档记录")
    @PreAuthorize("isAuthenticated()")
    public Result<UploadSessionResponse> completeSession(@PathVariable final String sessionId) {
        log.info("完成上传会话请求, sessionId={}", sessionId);

        final Long currentUserId = currentUserId();
        final com.promanage.service.dto.response.UploadSessionResponse response = uploadSessionService.completeSession(sessionId, currentUserId);

        log.info("上传会话完成, sessionId={}, documentId={}", sessionId, response.getDocumentId());
        return Result.success(toApiResponse(response));
    }

    @GetMapping("/{sessionId}/progress")
    @Operation(summary = "获取上传进度", description = "查询上传会话的当前进度和状态")
    @PreAuthorize("isAuthenticated()")
    public Result<UploadSessionResponse> getProgress(@PathVariable final String sessionId) {
        log.info("获取上传进度请求, sessionId={}", sessionId);

        final Long currentUserId = currentUserId();
        final com.promanage.service.dto.response.UploadSessionResponse response = uploadSessionService.getProgress(sessionId, currentUserId);

        return Result.success(toApiResponse(response));
    }

    private Long currentUserId() {
        return SecurityUtils.getCurrentUserId()
                .orElseThrow(() -> new AuthenticationCredentialsNotFoundException("用户未登录"));
    }

    private UploadSessionResponse toApiResponse(final com.promanage.service.dto.response.UploadSessionResponse serviceResponse) {
        return UploadSessionResponse.builder()
                .sessionId(serviceResponse.getSessionId())
                .status(serviceResponse.getStatus())
                .uploadedBytes(serviceResponse.getUploadedBytes())
                .totalSize(serviceResponse.getTotalSize())
                .uploadedChunks(serviceResponse.getUploadedChunks())
                .totalChunks(serviceResponse.getTotalChunks())
                .progressPercent(serviceResponse.getProgressPercent())
                .fileUrl(serviceResponse.getFileUrl())
                .documentId(serviceResponse.getDocumentId())
                .build();
    }
}
