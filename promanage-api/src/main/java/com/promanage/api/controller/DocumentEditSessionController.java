package com.promanage.api.controller;

import com.promanage.common.domain.Result;
import com.promanage.infrastructure.security.SecurityUtils;
import com.promanage.service.dto.request.HeartbeatEditSessionRequest;
import com.promanage.service.dto.request.StartEditSessionRequest;
import com.promanage.service.dto.response.EditSessionResponse;
import com.promanage.service.IDocumentEditSessionService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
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
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Slf4j
@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
@Tag(name = "文档编辑会话", description = "在线编辑会话管理与冲突检测")
public class DocumentEditSessionController {

    private final IDocumentEditSessionService editSessionService;

    @PostMapping("/documents/{documentId}/edit-sessions")
    @Operation(summary = "开始编辑会话", description = "为文档创建在线编辑会话，用于协作编辑锁和冲突检测")
    @PreAuthorize("@permissionService.canAccessDocument(authentication.principal.id, #documentId) or hasRole('SUPER_ADMIN')")
    public ResponseEntity<Result<EditSessionResponse>> startEditSession(@PathVariable final Long documentId,
                                                                             @Valid @RequestBody final StartEditSessionRequest request) {
        final Long currentUserId = currentUserId();
        final EditSessionResponse response = editSessionService.startSession(documentId, request, currentUserId);
        return ResponseEntity.status(HttpStatus.CREATED).body(Result.success(response));
    }

    @PutMapping("/documents/{documentId}/edit-sessions/{sessionId}/heartbeat")
    @Operation(summary = "编辑会话心跳", description = "维持编辑会话活跃状态并检测版本冲突")
    @PreAuthorize("@permissionService.canAccessDocument(authentication.principal.id, #documentId) or hasRole('SUPER_ADMIN')")
    public Result<EditSessionResponse> heartbeatEditSession(@PathVariable Long documentId,
                                                                 @PathVariable final String sessionId,
                                                                 @Valid @RequestBody final HeartbeatEditSessionRequest request) {
        final Long currentUserId = currentUserId();
        final EditSessionResponse response = editSessionService.heartbeat(sessionId, request, currentUserId);
        return Result.success(response);
    }

    @GetMapping("/documents/{documentId}/edit-sessions")
    @Operation(summary = "获取活跃编辑会话", description = "获取文档的所有活跃编辑会话列表")
    @PreAuthorize("@permissionService.canAccessDocument(authentication.principal.id, #documentId) or hasRole('SUPER_ADMIN')")
    public Result<List<EditSessionResponse>> listEditSessions(@PathVariable final Long documentId) {
        final Long currentUserId = currentUserId();
        final List<EditSessionResponse> sessions = editSessionService.listActiveSessions(documentId, currentUserId);
        return Result.success(sessions);
    }

    @DeleteMapping("/documents/{documentId}/edit-sessions/{sessionId}")
    @Operation(summary = "关闭编辑会话", description = "正常结束编辑会话，释放编辑锁")
    @PreAuthorize("@permissionService.canAccessDocument(authentication.principal.id, #documentId) or hasRole('SUPER_ADMIN')")
    public Result<EditSessionResponse> closeEditSession(@PathVariable Long documentId,
                                                              @PathVariable final String sessionId) {
        final Long currentUserId = currentUserId();
        final EditSessionResponse response = editSessionService.closeSession(sessionId, currentUserId);
        return Result.success(response);
    }

    private Long currentUserId() {
        return SecurityUtils.getCurrentUserId()
                .orElseThrow(() -> new AuthenticationCredentialsNotFoundException("用户未登录"));
    }
}
