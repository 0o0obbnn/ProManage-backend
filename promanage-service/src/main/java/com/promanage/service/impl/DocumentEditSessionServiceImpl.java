package com.promanage.service.impl;

import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.promanage.common.domain.ResultCode;
import com.promanage.common.exception.BusinessException;
import com.promanage.service.dto.request.HeartbeatEditSessionRequest;
import com.promanage.service.dto.request.StartEditSessionRequest;
import com.promanage.service.dto.response.EditSessionResponse;
import com.promanage.service.entity.Document;
import com.promanage.service.entity.DocumentEditSession;
import com.promanage.service.mapper.DocumentEditSessionMapper;
import com.promanage.service.mapper.DocumentMapper;
import com.promanage.service.service.IDocumentEditSessionService;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Service
@RequiredArgsConstructor
public class DocumentEditSessionServiceImpl implements IDocumentEditSessionService {

    private static final long SESSION_TIMEOUT_MINUTES = 5;
    private static final String STATUS_ACTIVE = "ACTIVE";
    private static final String STATUS_EXPIRED = "EXPIRED";
    private static final String STATUS_CLOSED = "CLOSED";

    private final DocumentEditSessionMapper editSessionMapper;
    private final DocumentMapper documentMapper;

    @Override
    @Transactional
    public EditSessionResponse startSession(Long documentId, StartEditSessionRequest request, Long editorId) {
        closeExistingSessions(documentId, editorId);

        Document document = documentMapper.selectById(documentId);
        if (document == null || Boolean.TRUE.equals(document.getDeleted())) {
            throw new BusinessException(ResultCode.NOT_FOUND, "文档不存在");
        }

        Long baseVersion = document.getVersion() != null ? document.getVersion() : 1L;

        DocumentEditSession session = new DocumentEditSession();
        session.setSessionId(UUID.randomUUID().toString());
        session.setDocumentId(documentId);
        session.setProjectId(request.getProjectId() != null ? request.getProjectId() : document.getProjectId());
        session.setEditorId(editorId);
        session.setStatus(STATUS_ACTIVE);
        session.setBaseVersion(baseVersion);
        session.setCurrentVersion(baseVersion);
        session.setHasConflict(false);
        session.setLastHeartbeatAt(LocalDateTime.now());
        session.setStartedAt(LocalDateTime.now());
        session.setCreatorId(editorId);
        session.setDeleted(false);
        session.setVersion(1L);

        editSessionMapper.insert(session);
        log.info("创建编辑会话成功, sessionId={}, documentId={}, editorId={}",
                session.getSessionId(), documentId, editorId);

        return toResponse(session);
    }

    @Override
    @Transactional
    public EditSessionResponse heartbeat(String sessionId, HeartbeatEditSessionRequest request, Long editorId) {
        DocumentEditSession session = editSessionMapper.findBySessionId(sessionId);
        if (session == null || Boolean.TRUE.equals(session.getDeleted())) {
            throw new BusinessException(ResultCode.NOT_FOUND, "编辑会话不存在");
        }
        if (!session.getEditorId().equals(editorId)) {
            throw new BusinessException(ResultCode.FORBIDDEN, "无权操作此编辑会话");
        }
        if (STATUS_CLOSED.equals(session.getStatus())) {
            throw new BusinessException(ResultCode.BUSINESS_ERROR, "编辑会话已关闭");
        }
        if (isExpired(session)) {
            expireSession(session);
            throw new BusinessException(ResultCode.BUSINESS_ERROR, "编辑会话已过期");
        }

        Document document = documentMapper.selectById(session.getDocumentId());
        Long documentVersion = document != null && document.getVersion() != null ? document.getVersion() : 1L;
        boolean hasConflict = request.getClientVersion() != null
                && !request.getClientVersion().equals(documentVersion);

        session.setCurrentVersion(documentVersion);
        session.setHasConflict(hasConflict);
        session.setLastHeartbeatAt(LocalDateTime.now());
        session.setUpdaterId(editorId);

        editSessionMapper.updateById(session);

        log.info("编辑会话心跳成功, sessionId={}, hasConflict={}", sessionId, hasConflict);
        return toResponse(session);
    }

    @Override
    @Transactional
    public EditSessionResponse closeSession(String sessionId, Long editorId) {
        DocumentEditSession session = editSessionMapper.findBySessionId(sessionId);
        if (session == null || Boolean.TRUE.equals(session.getDeleted())) {
            throw new BusinessException(ResultCode.NOT_FOUND, "编辑会话不存在");
        }
        if (!session.getEditorId().equals(editorId)) {
            throw new BusinessException(ResultCode.FORBIDDEN, "无权操作此编辑会话");
        }

        session.setStatus(STATUS_CLOSED);
        session.setEndedAt(LocalDateTime.now());
        session.setUpdaterId(editorId);
        editSessionMapper.updateById(session);

        log.info("关闭编辑会话成功, sessionId={}", sessionId);
        return toResponse(session);
    }

    @Override
    @Transactional(readOnly = true)
    public List<EditSessionResponse> listActiveSessions(Long documentId, Long editorId) {
        List<DocumentEditSession> sessions = editSessionMapper.findActiveByDocumentId(documentId);

        return sessions.stream()
                .filter(s -> !isExpired(s))
                .map(this::toResponse)
                .toList();
    }

    private void closeExistingSessions(Long documentId, Long editorId) {
        LambdaUpdateWrapper<DocumentEditSession> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(DocumentEditSession::getDocumentId, documentId)
                .eq(DocumentEditSession::getEditorId, editorId)
                .eq(DocumentEditSession::getStatus, STATUS_ACTIVE)
                .eq(DocumentEditSession::getDeleted, false)
                .set(DocumentEditSession::getStatus, STATUS_CLOSED)
                .set(DocumentEditSession::getEndedAt, LocalDateTime.now());
        editSessionMapper.update(wrapper);
    }

    private boolean isExpired(DocumentEditSession session) {
        if (session.getLastHeartbeatAt() == null) {
            return true;
        }
        return session.getLastHeartbeatAt().plusMinutes(SESSION_TIMEOUT_MINUTES).isBefore(LocalDateTime.now());
    }

    private void expireSession(DocumentEditSession session) {
        session.setStatus(STATUS_EXPIRED);
        session.setUpdaterId(session.getEditorId());
        editSessionMapper.updateById(session);
    }

    private EditSessionResponse toResponse(DocumentEditSession session) {
        return EditSessionResponse.builder()
                .sessionId(session.getSessionId())
                .documentId(session.getDocumentId())
                .projectId(session.getProjectId())
                .editorId(session.getEditorId())
                .status(session.getStatus())
                .baseVersion(session.getBaseVersion())
                .currentVersion(session.getCurrentVersion())
                .hasConflict(session.getHasConflict())
                .lastHeartbeatAt(session.getLastHeartbeatAt())
                .startedAt(session.getStartedAt())
                .endedAt(session.getEndedAt())
                .build();
    }
}
