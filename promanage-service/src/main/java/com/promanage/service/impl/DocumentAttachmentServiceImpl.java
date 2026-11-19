package com.promanage.service.impl;

import java.util.Locale;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.promanage.common.domain.ResultCode;
import com.promanage.common.exception.BusinessException;
import com.promanage.service.entity.DocumentAttachment;
import com.promanage.infrastructure.minio.MinioService;
import com.promanage.service.mapper.DocumentAttachmentMapper;
import com.promanage.service.IDocumentAttachmentService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Paths;
import java.util.List;
import java.util.Set;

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

    private static final Set<String> ALLOWED_EXTENSIONS = Set.of(
        "pdf", "doc", "docx", "xls", "xlsx", "ppt", "pptx",
        "png", "jpg", "jpeg", "gif", "zip", "txt", "csv", "md"
    );

    private final DocumentAttachmentMapper documentAttachmentMapper;

    @Autowired(required = false)
    private MinioService minioService;

    @Value("${minio.enabled:false}")
    private boolean minioEnabled;

    @Override
    public List<DocumentAttachment> listAttachments(final Long documentId) {
        final LambdaQueryWrapper<DocumentAttachment> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(DocumentAttachment::getDocumentId, documentId)
               .orderByDesc(DocumentAttachment::getCreateTime);
        return documentAttachmentMapper.selectList(wrapper);
    }

    @Override
    public DocumentAttachment uploadAttachment(final Long documentId, final MultipartFile file, final Long uploaderId) {
        validateFile(file);

        final String originalName = file.getOriginalFilename();
        final String safeName = sanitizeFileName(originalName);
        final String ext = getFileExtension(originalName);
        // OWASP: 应用生成 UUID 文件名（不信任用户原名）
        final String storedFileName = java.util.UUID.randomUUID().toString() + "." + ext;
        final String filePath = resolveAttachmentPath(documentId, file, storedFileName);

        final DocumentAttachment attachment = new DocumentAttachment();
        attachment.setDocumentId(documentId);
        attachment.setFileName(safeName);        // 显示用原名（已净化）
        attachment.setFilePath(filePath);         // 存储路径用 UUID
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
     * 校验上传文件：非空 + 大小限制 + 扩展名白名单 + Magic Number
     */
    private void validateFile(final MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "上传文件不能为空");
        }
        if (file.getSize() > MAX_ATTACHMENT_SIZE) {
            throw new BusinessException(ResultCode.PARAM_ERROR,
                    "附件大小超出限制（最大 " + (MAX_ATTACHMENT_SIZE / 1024 / 1024) + "MB）");
        }
        final String originalName = file.getOriginalFilename();
        if (originalName == null || originalName.isBlank()) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "文件名不能为空");
        }
        // OWASP: 扩展名白名单校验
        final String ext = getFileExtension(originalName).toLowerCase(Locale.ROOT);
        if (!ALLOWED_EXTENSIONS.contains(ext)) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "不支持的文件类型: " + ext);
        }
        // OWASP: Magic Number 校验（不信任 Content-Type）
        try {
            if (!FileTypeSignature.validate(file, ext)) {
                throw new BusinessException(ResultCode.PARAM_ERROR, "文件内容与扩展名不匹配（Magic Number 校验失败）");
            }
        } catch (IOException e) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "文件读取失败", e);
        }
    }

    private String getFileExtension(final String filename) {
        final int dotIdx = filename.lastIndexOf('.');
        return dotIdx >= 0 ? filename.substring(dotIdx + 1) : "";
    }

    /**
     * 净化文件名：提取纯文件名部分，防止路径遍历攻击。
     * <p>
     * Paths.get(name).getFileName() 会剥离目录前缀（如 "../../etc/passwd" → "passwd"）。
     * </p>
     */
    private String sanitizeFileName(final String originalName) {
        if (originalName == null || originalName.isBlank()) {
            return "unnamed";
        }
        return Paths.get(originalName).getFileName().toString();
    }

    /**
     * Resolve attachment file path: use MinIO when enabled, fall back to local path otherwise.
     */
    private String resolveAttachmentPath(final Long documentId, final MultipartFile file, final String safeName) {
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
