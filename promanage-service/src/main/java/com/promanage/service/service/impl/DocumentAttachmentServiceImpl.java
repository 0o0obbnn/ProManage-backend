package com.promanage.service.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.promanage.common.domain.ResultCode;
import com.promanage.common.exception.BusinessException;
import com.promanage.service.entity.DocumentAttachment;
import com.promanage.service.infrastructure.minio.MinioService;
import com.promanage.service.mapper.DocumentAttachmentMapper;
import com.promanage.service.service.IDocumentAttachmentService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.nio.file.Paths;
import java.util.List;

/**
 * 文档附件服务实现
 * <p>
 * 负责：附件列表查询、文件校验、文件名净化（防路径遍历）、附件记录持久化。
 * </p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class DocumentAttachmentServiceImpl implements IDocumentAttachmentService {

    private static final long MAX_ATTACHMENT_SIZE = 50 * 1024 * 1024; // 50MB

    private final DocumentAttachmentMapper documentAttachmentMapper;

    @Autowired(required = false)
    private MinioService minioService;

    @Value("${minio.enabled:false}")
    private boolean minioEnabled;

    @Override
    public List<DocumentAttachment> listAttachments(Long documentId) {
        LambdaQueryWrapper<DocumentAttachment> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(DocumentAttachment::getDocumentId, documentId)
               .orderByDesc(DocumentAttachment::getCreateTime);
        return documentAttachmentMapper.selectList(wrapper);
    }

    @Override
    public DocumentAttachment uploadAttachment(Long documentId, MultipartFile file, Long uploaderId) {
        validateFile(file);

        String originalName = file.getOriginalFilename();
        String safeName = sanitizeFileName(originalName);

        String filePath = resolveAttachmentPath(documentId, file, safeName);

        DocumentAttachment attachment = new DocumentAttachment();
        attachment.setDocumentId(documentId);
        attachment.setFileName(safeName);
        attachment.setFilePath(filePath);
        attachment.setFileSize(file.getSize());
        attachment.setMimeType(file.getContentType());
        attachment.setUploaderId(uploaderId);
        attachment.setCreatorId(uploaderId);
        attachment.setUpdaterId(uploaderId);

        documentAttachmentMapper.insert(attachment);
        log.info("附件记录已保存, documentId={}, attachmentId={}, fileName={}",
                documentId, attachment.getId(), safeName);
        return attachment;
    }

    /**
     * 校验上传文件：非空 + 大小限制
     */
    private void validateFile(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "上传文件不能为空");
        }
        if (file.getSize() > MAX_ATTACHMENT_SIZE) {
            throw new BusinessException(ResultCode.PARAM_ERROR,
                    "附件大小超出限制（最大 " + (MAX_ATTACHMENT_SIZE / 1024 / 1024) + "MB）");
        }
    }

    /**
     * 净化文件名：提取纯文件名部分，防止路径遍历攻击。
     * <p>
     * Paths.get(name).getFileName() 会剥离目录前缀（如 "../../etc/passwd" → "passwd"）。
     * </p>
     */
    private String sanitizeFileName(String originalName) {
        if (originalName == null || originalName.isBlank()) {
            return "unnamed";
        }
        return Paths.get(originalName).getFileName().toString();
    }

    /**
     * Resolve attachment file path: use MinIO when enabled, fall back to local path otherwise.
     */
    private String resolveAttachmentPath(Long documentId, MultipartFile file, String safeName) {
        if (minioEnabled && minioService != null) {
            try {
                return minioService.upload(
                        file.getInputStream(),
                        file.getSize(),
                        file.getContentType()
                );
            } catch (Exception e) {
                log.warn("MinIO upload failed for attachment, falling back to local path", e);
            }
        }
        return "/uploads/" + documentId + "/" + safeName;
    }
}
