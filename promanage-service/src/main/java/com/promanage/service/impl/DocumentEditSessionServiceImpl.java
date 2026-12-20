package com.promanage.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.promanage.common.domain.ResultCode;
import com.promanage.common.exception.BusinessException;
import com.promanage.service.IDocumentEditSessionService;
import com.promanage.service.dto.request.HeartbeatEditSessionRequest;
import com.promanage.service.dto.request.StartEditSessionRequest;
import com.promanage.service.dto.response.EditSessionResponse;
import com.promanage.service.entity.DocumentEditSession;
import com.promanage.service.mapper.DocumentEditSessionMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 文档编辑会话服务实现（M1-06，对齐 V2.0.13 实体）。
 * <p>
 * V2 规格简化了 edit_session 字段（去除 base_version/current_version/has_conflict 等
 * 冲突检测字段）。冲突检测逻辑待 M3 业务接入层补全。
 * </p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class DocumentEditSessionServiceImpl implements IDocumentEditSessionService {

    private final DocumentEditSessionMapper editSessionMapper;

    @Override
    public EditSessionResponse startSession(final Long documentId, StartEditSessionRequest request, final Long editorId) {
        final DocumentEditSession session = new DocumentEditSession();
        session.setDocumentId(documentId);
        session.setUserId(editorId);
        session.setSessionToken(java.util.UUID.randomUUID().toString());
        session.setStatus(1);
        session.setLastHeartbeat(LocalDateTime.now());
        session.setOrganizationId(1L);
        editSessionMapper.insert(session);
        return toResponse(session);
    }

    @Override
    public EditSessionResponse heartbeat(final String sessionToken, HeartbeatEditSessionRequest request, Long editorId) {
        final DocumentEditSession session = findByToken(sessionToken);
        session.setLastHeartbeat(LocalDateTime.now());
        editSessionMapper.updateById(session);
        return toResponse(session);
    }

    @Override
    public EditSessionResponse closeSession(final String sessionToken, Long editorId) {
        final DocumentEditSession session = findByToken(sessionToken);
        session.setStatus(0);
        editSessionMapper.updateById(session);
        return toResponse(session);
    }

    @Override
    public List<EditSessionResponse> listActiveSessions(final Long documentId, Long editorId) {
        final List<DocumentEditSession> sessions = editSessionMapper.selectList(
                new LambdaQueryWrapper<DocumentEditSession>()
                        .eq(DocumentEditSession::getDocumentId, documentId)
                        .eq(DocumentEditSession::getStatus, 1));
        return sessions.stream().map(this::toResponse).toList();
    }

    private DocumentEditSession findByToken(final String sessionToken) {
        final DocumentEditSession session = editSessionMapper.selectOne(
                new LambdaQueryWrapper<DocumentEditSession>()
                        .eq(DocumentEditSession::getSessionToken, sessionToken));
        if (session == null) {
            throw new BusinessException(ResultCode.DATA_NOT_FOUND, "编辑会话不存在: " + sessionToken);
        }
        return session;
    }

    private EditSessionResponse toResponse(final DocumentEditSession session) {
        final EditSessionResponse resp = new EditSessionResponse();
        resp.setSessionId(session.getSessionToken());
        resp.setDocumentId(session.getDocumentId());
        resp.setEditorId(session.getUserId());
        resp.setStatus(session.getStatus() != null && session.getStatus() == 1 ? "ACTIVE" : "CLOSED");
        resp.setLastHeartbeatAt(session.getLastHeartbeat());
        return resp;
    }
}
