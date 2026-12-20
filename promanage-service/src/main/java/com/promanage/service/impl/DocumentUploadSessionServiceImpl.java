package com.promanage.service.impl;

import com.promanage.common.domain.ResultCode;
import com.promanage.common.exception.BusinessException;
import com.promanage.service.IDocumentUploadSessionService;
import com.promanage.service.dto.request.StartUploadSessionRequest;
import com.promanage.service.dto.response.UploadSessionResponse;
import com.promanage.service.entity.DocumentUploadSession;
import com.promanage.service.mapper.DocumentUploadSessionMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

/**
 * 文档上传会话服务实现（M1-06，对齐 V2.0.14 实体）。
 * <p>
 * V2 规格简化了 upload_session 字段（去除 total_chunks/uploaded_bytes/content_type 等，
 * 用 uploaded_chunks JSON text 承载分片进度）。分片拼装与对象存储逻辑待 M3 业务接入层补全。
 * </p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class DocumentUploadSessionServiceImpl implements IDocumentUploadSessionService {

    private final DocumentUploadSessionMapper sessionMapper;

    @Override
    public UploadSessionResponse startSession(final StartUploadSessionRequest request, final Long uploaderId) {
        final DocumentUploadSession session = new DocumentUploadSession();
        session.setUploadId(java.util.UUID.randomUUID().toString());
        session.setProjectId(request.getProjectId());
        session.setFileName(request.getFileName());
        session.setFileSize(request.getTotalSize() != null ? request.getTotalSize() : 0L);
        session.setChunkSize(request.getChunkSize() != null ? request.getChunkSize().intValue() : 0);
        session.setUploadedChunks("[]");
        session.setStatus(0);
        session.setUserId(uploaderId);
        session.setOrganizationId(1L);
        sessionMapper.insert(session);
        return toResponse(session);
    }

    @Override
    public UploadSessionResponse appendChunk(final String uploadId, byte[] chunkData, int chunkIndex, Long uploaderId) {
        // TODO M3: 分片写入对象存储 + 更新 uploaded_chunks JSON
        final DocumentUploadSession session = findByUploadId(uploadId);
        return toResponse(session);
    }

    @Override
    public UploadSessionResponse completeSession(final String uploadId, Long uploaderId) {
        final DocumentUploadSession session = findByUploadId(uploadId);
        session.setStatus(1);
        sessionMapper.updateById(session);
        return toResponse(session);
    }

    @Override
    public UploadSessionResponse getProgress(final String uploadId, Long uploaderId) {
        return toResponse(findByUploadId(uploadId));
    }

    private DocumentUploadSession findByUploadId(final String uploadId) {
        final DocumentUploadSession session = sessionMapper.findByUploadId(uploadId);
        if (session == null) {
            throw new BusinessException(ResultCode.DATA_NOT_FOUND, "上传会话不存在: " + uploadId);
        }
        return session;
    }

    private UploadSessionResponse toResponse(final DocumentUploadSession session) {
        final UploadSessionResponse resp = new UploadSessionResponse();
        resp.setSessionId(session.getUploadId());
        resp.setStatus(session.getStatus() == null ? "IN_PROGRESS"
                : switch (session.getStatus()) {
                    case 1 -> "COMPLETED";
                    case 2 -> "CANCELLED";
                    default -> "IN_PROGRESS";
                });
        resp.setTotalSize(session.getFileSize());
        resp.setDocumentId(session.getProjectId());
        return resp;
    }
}
