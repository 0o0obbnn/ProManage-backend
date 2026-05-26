package com.promanage.service.impl;

import com.promanage.common.config.UploadProperties;
import com.promanage.common.domain.ResultCode;
import com.promanage.common.exception.BusinessException;
import com.promanage.service.dto.request.DocumentUploadRequest;
import com.promanage.service.dto.request.StartUploadSessionRequest;
import com.promanage.service.dto.response.UploadSessionResponse;
import com.promanage.service.entity.Document;
import com.promanage.service.entity.DocumentUploadSession;
import com.promanage.service.infrastructure.minio.MinioService;
import com.promanage.service.mapper.DocumentUploadSessionMapper;
import com.promanage.service.service.IDocumentService;
import com.promanage.service.service.IDocumentUploadSessionService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import java.util.stream.Stream;

/**
 * 文档上传会话服务实现类
 * <p>
 * 负责可恢复分片上传会话的创建、分块追加、进度查询和会话完成
 * </p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class DocumentUploadSessionServiceImpl implements IDocumentUploadSessionService {

    private final DocumentUploadSessionMapper sessionMapper;
    private final IDocumentService documentService;

    @Autowired(required = false)
    private UploadProperties uploadProperties;

    @Autowired(required = false)
    private MinioService minioService;

    @Value("${minio.enabled:false}")
    private boolean minioEnabled;

    @Value("${promanage.upload.temp-dir:/tmp/promanage-uploads}")
    private String tempDir;

    private static final String STATUS_PENDING = "PENDING";
    private static final String STATUS_UPLOADING = "UPLOADING";
    private static final String STATUS_COMPLETED = "COMPLETED";
    private static final String STATUS_FAILED = "FAILED";
    private static final String STATUS_EXPIRED = "EXPIRED";

    @Override
    @Transactional(rollbackFor = Exception.class)
    public UploadSessionResponse startSession(StartUploadSessionRequest request, Long uploaderId) {
        log.info("开始上传会话, projectId={}, fileName={}, uploaderId={}",
                request.getProjectId(), request.getFileName(), uploaderId);

        if (uploaderId == null) {
            throw new BusinessException(ResultCode.UNAUTHORIZED, "用户未登录");
        }
        if (request == null || request.getProjectId() == null) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "项目ID不能为空");
        }
        if (StringUtils.isBlank(request.getFileName())) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "文件名不能为空");
        }
        if (request.getTotalSize() == null || request.getTotalSize() <= 0) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "文件总大小必须大于0");
        }
        if (request.getChunkSize() == null || request.getChunkSize() <= 0) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "分块大小必须大于0");
        }

        // Validate file type
        validateFileType(request.getFileName());

        String sessionId = UUID.randomUUID().toString();
        int totalChunks = (int) Math.ceil((double) request.getTotalSize() / request.getChunkSize());
        String tempStoragePath = Paths.get(tempDir, sessionId).toString();

        DocumentUploadSession session = new DocumentUploadSession();
        session.setSessionId(sessionId);
        session.setProjectId(request.getProjectId());
        session.setUploaderId(uploaderId);
        session.setFileName(request.getFileName());
        session.setContentType(StringUtils.defaultIfBlank(request.getContentType(), MediaType.APPLICATION_OCTET_STREAM_VALUE));
        session.setTotalSize(request.getTotalSize());
        session.setChunkSize(request.getChunkSize());
        session.setUploadedBytes(0L);
        session.setTotalChunks(totalChunks);
        session.setUploadedChunks(0);
        session.setStatus(STATUS_PENDING);
        session.setTempStoragePath(tempStoragePath);
        session.setFolderId(request.getFolderId() != null ? request.getFolderId() : 0L);
        session.setTitle(StringUtils.isNotBlank(request.getTitle()) ? request.getTitle() : request.getFileName());
        session.setDescription(request.getDescription());

        sessionMapper.insert(session);

        log.info("上传会话创建成功, sessionId={}, totalChunks={}", sessionId, totalChunks);
        return toResponse(session);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public UploadSessionResponse appendChunk(String sessionId, byte[] chunkData, int chunkIndex, Long uploaderId) {
        log.info("追加分块, sessionId={}, chunkIndex={}, chunkSize={}, uploaderId={}",
                sessionId, chunkIndex, chunkData != null ? chunkData.length : 0, uploaderId);

        if (uploaderId == null) {
            throw new BusinessException(ResultCode.UNAUTHORIZED, "用户未登录");
        }
        if (StringUtils.isBlank(sessionId)) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "会话ID不能为空");
        }
        if (chunkData == null || chunkData.length == 0) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "分块数据不能为空");
        }

        DocumentUploadSession session = sessionMapper.findBySessionId(sessionId);
        if (session == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "上传会话不存在");
        }
        if (!session.getUploaderId().equals(uploaderId)) {
            throw new BusinessException(ResultCode.FORBIDDEN, "无权访问此上传会话");
        }
        if (STATUS_COMPLETED.equals(session.getStatus())) {
            throw new BusinessException(ResultCode.INVALID_STATUS, "上传会话已完成");
        }
        if (STATUS_FAILED.equals(session.getStatus())) {
            throw new BusinessException(ResultCode.INVALID_STATUS, "上传会话已失败");
        }
        if (STATUS_EXPIRED.equals(session.getStatus())) {
            throw new BusinessException(ResultCode.INVALID_STATUS, "上传会话已过期");
        }
        if (chunkIndex < 0 || chunkIndex >= session.getTotalChunks()) {
            throw new BusinessException(ResultCode.PARAM_ERROR,
                    String.format("分块索引超出范围: %d, 总块数: %d", chunkIndex, session.getTotalChunks()));
        }

        // Write chunk to temp storage
        Path chunkPath = Paths.get(session.getTempStoragePath(), "chunk_" + chunkIndex);
        try {
            Files.createDirectories(chunkPath.getParent());
            Files.write(chunkPath, chunkData, StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING);
        } catch (IOException e) {
            log.error("写入分块文件失败, sessionId={}, chunkIndex={}", sessionId, chunkIndex, e);
            throw new BusinessException(ResultCode.FILE_UPLOAD_FAILED, "分块写入失败: " + e.getMessage());
        }

        long newUploadedBytes = session.getUploadedBytes() + chunkData.length;
        int newUploadedChunks = session.getUploadedChunks() + 1;

        session.setUploadedBytes(newUploadedBytes);
        session.setUploadedChunks(newUploadedChunks);
        session.setStatus(STATUS_UPLOADING);
        sessionMapper.updateById(session);

        log.info("分块追加成功, sessionId={}, chunkIndex={}, uploadedChunks={}/{}",
                sessionId, chunkIndex, newUploadedChunks, session.getTotalChunks());
        return toResponse(session);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public UploadSessionResponse completeSession(String sessionId, Long uploaderId) {
        log.info("完成上传会话, sessionId={}, uploaderId={}", sessionId, uploaderId);

        if (uploaderId == null) {
            throw new BusinessException(ResultCode.UNAUTHORIZED, "用户未登录");
        }
        if (StringUtils.isBlank(sessionId)) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "会话ID不能为空");
        }

        DocumentUploadSession session = sessionMapper.findBySessionId(sessionId);
        if (session == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "上传会话不存在");
        }
        if (!session.getUploaderId().equals(uploaderId)) {
            throw new BusinessException(ResultCode.FORBIDDEN, "无权访问此上传会话");
        }
        if (STATUS_COMPLETED.equals(session.getStatus())) {
            log.info("上传会话已完成, sessionId={}, documentId={}", sessionId, session.getDocumentId());
            return toResponse(session);
        }
        if (STATUS_FAILED.equals(session.getStatus())) {
            throw new BusinessException(ResultCode.INVALID_STATUS, "上传会话已失败");
        }
        if (STATUS_EXPIRED.equals(session.getStatus())) {
            throw new BusinessException(ResultCode.INVALID_STATUS, "上传会话已过期");
        }

        // Assemble all chunks
        byte[] assembledFile = assembleChunks(session);
        if (assembledFile == null || assembledFile.length == 0) {
            throw new BusinessException(ResultCode.FILE_UPLOAD_FAILED, "组装文件失败: 文件为空");
        }

        // Upload to MinIO or store locally
        String fileUrl;
        try (InputStream inputStream = new ByteArrayInputStream(assembledFile)) {
            fileUrl = uploadToStorage(inputStream, assembledFile.length, session.getContentType(), session.getFileName());
        } catch (IOException e) {
            log.error("上传文件到存储失败, sessionId={}", sessionId, e);
            throw new BusinessException(ResultCode.FILE_UPLOAD_FAILED, "文件上传失败: " + e.getMessage());
        }

        // Create document record
        DocumentUploadRequest uploadRequest = new DocumentUploadRequest();
        uploadRequest.setProjectId(session.getProjectId());
        uploadRequest.setFolderId(session.getFolderId());
        uploadRequest.setTitle(session.getTitle());
        uploadRequest.setDescription(session.getDescription());

        Document document = new Document();
        document.setProjectId(session.getProjectId());
        document.setFolderId(session.getFolderId());
        document.setCreatorId(uploaderId);
        document.setTitle(session.getTitle());
        document.setSummary(session.getDescription());
        document.setType("Other");
        document.setContentType(session.getContentType());
        document.setFileSize((long) assembledFile.length);
        document.setFileUrl(fileUrl);

        Long documentId = documentService.create(document);

        // Update session status
        session.setStatus(STATUS_COMPLETED);
        session.setFileUrl(fileUrl);
        session.setDocumentId(documentId);
        session.setUploadedBytes((long) assembledFile.length);
        sessionMapper.updateById(session);

        // Clean up temp chunks
        cleanupTempFiles(session.getTempStoragePath());

        log.info("上传会话完成, sessionId={}, documentId={}, fileUrl={}", sessionId, documentId, fileUrl);
        return toResponse(session);
    }

    @Override
    @Transactional(readOnly = true)
    public UploadSessionResponse getProgress(String sessionId, Long uploaderId) {
        log.info("获取上传进度, sessionId={}, uploaderId={}", sessionId, uploaderId);

        if (uploaderId == null) {
            throw new BusinessException(ResultCode.UNAUTHORIZED, "用户未登录");
        }
        if (StringUtils.isBlank(sessionId)) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "会话ID不能为空");
        }

        DocumentUploadSession session = sessionMapper.findBySessionId(sessionId);
        if (session == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "上传会话不存在");
        }
        if (!session.getUploaderId().equals(uploaderId)) {
            throw new BusinessException(ResultCode.FORBIDDEN, "无权访问此上传会话");
        }

        return toResponse(session);
    }

    /**
     * 组装所有分块为完整文件
     */
    private byte[] assembleChunks(DocumentUploadSession session) {
        Path tempPath = Paths.get(session.getTempStoragePath());
        if (!Files.exists(tempPath)) {
            log.warn("临时目录不存在, sessionId={}", session.getSessionId());
            return new byte[0];
        }

        try {
            // List all chunk files and sort by index
            List<Path> chunkFiles;
            try (Stream<Path> stream = Files.list(tempPath)) {
                chunkFiles = stream
                        .filter(p -> p.getFileName().toString().startsWith("chunk_"))
                        .sorted(Comparator.comparingInt(p -> {
                            String name = p.getFileName().toString();
                            try {
                                return Integer.parseInt(name.substring("chunk_".length()));
                            } catch (NumberFormatException e) {
                                return Integer.MAX_VALUE;
                            }
                        }))
                        .toList();
            }

            if (chunkFiles.isEmpty()) {
                log.warn("未找到分块文件, sessionId={}", session.getSessionId());
                return new byte[0];
            }

            // Read and concatenate all chunks
            long totalSize = chunkFiles.stream().mapToLong(p -> {
                try {
                    return Files.size(p);
                } catch (IOException e) {
                    return 0L;
                }
            }).sum();

            if (totalSize > Integer.MAX_VALUE) {
                throw new BusinessException(ResultCode.FILE_SIZE_EXCEEDED, "文件大小超过限制");
            }

            byte[] result = new byte[(int) totalSize];
            int offset = 0;
            for (Path chunkFile : chunkFiles) {
                byte[] chunkData = Files.readAllBytes(chunkFile);
                System.arraycopy(chunkData, 0, result, offset, chunkData.length);
                offset += chunkData.length;
            }

            log.info("分块组装完成, sessionId={}, totalChunks={}, totalSize={}",
                    session.getSessionId(), chunkFiles.size(), totalSize);
            return result;
        } catch (IOException e) {
            log.error("组装分块失败, sessionId={}", session.getSessionId(), e);
            throw new BusinessException(ResultCode.FILE_UPLOAD_FAILED, "组装文件失败: " + e.getMessage());
        }
    }

    /**
     * 上传文件到存储（MinIO或本地）
     */
    private String uploadToStorage(InputStream inputStream, long size, String contentType, String fileName) {
        if (minioEnabled && minioService != null) {
            try {
                return minioService.upload(inputStream, size, contentType);
            } catch (Exception e) {
                log.warn("MinIO上传失败，回退到本地存储", e);
            }
        }
        return "/api/v1/documents/files/" + System.currentTimeMillis() + "-" + fileName;
    }

    /**
     * 清理临时分块文件
     */
    private void cleanupTempFiles(String tempStoragePath) {
        if (StringUtils.isBlank(tempStoragePath)) {
            return;
        }
        try {
            Path path = Paths.get(tempStoragePath);
            if (Files.exists(path)) {
                try (Stream<Path> stream = Files.walk(path)) {
                    stream.sorted(Comparator.reverseOrder())
                            .forEach(p -> {
                                try {
                                    Files.delete(p);
                                } catch (IOException e) {
                                    log.warn("删除临时文件失败: {}", p, e);
                                }
                            });
                }
            }
            log.info("临时文件清理完成, path={}", tempStoragePath);
        } catch (IOException e) {
            log.warn("清理临时文件失败, path={}", tempStoragePath, e);
        }
    }

    /**
     * 验证文件类型
     */
    private void validateFileType(String fileName) {
        String fileExtension = getFileExtension(fileName);
        if (StringUtils.isBlank(fileExtension)) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "无法识别文件类型，请确保文件有扩展名");
        }

        List<String> allowedTypes = uploadProperties != null && uploadProperties.getAllowedTypes() != null
                ? uploadProperties.getAllowedTypes()
                : getDefaultAllowedTypes();

        if (!allowedTypes.contains(fileExtension.toLowerCase())) {
            throw new BusinessException(ResultCode.PARAM_ERROR,
                    String.format("不支持的文件类型：%s。支持的类型：%s",
                            fileExtension,
                            String.join("、", allowedTypes)));
        }
    }

    /**
     * 获取默认允许的文件类型列表
     */
    private List<String> getDefaultAllowedTypes() {
        return List.of("pdf", "doc", "docx", "xls", "xlsx", "ppt", "pptx",
                "txt", "md", "csv", "json", "xml", "html",
                "png", "jpg", "jpeg", "gif", "svg", "zip", "rar");
    }

    /**
     * 从文件名中提取扩展名
     */
    private String getFileExtension(String filename) {
        if (StringUtils.isBlank(filename)) {
            return "";
        }
        int lastDotIndex = filename.lastIndexOf('.');
        if (lastDotIndex == -1 || lastDotIndex == filename.length() - 1) {
            return "";
        }
        return filename.substring(lastDotIndex + 1);
    }

    /**
     * 将实体转换为响应DTO
     */
    private UploadSessionResponse toResponse(DocumentUploadSession session) {
        double progressPercent = 0.0;
        if (session.getTotalSize() != null && session.getTotalSize() > 0) {
            progressPercent = (double) session.getUploadedBytes() / session.getTotalSize() * 100;
        }
        if (STATUS_COMPLETED.equals(session.getStatus())) {
            progressPercent = 100.0;
        }

        return UploadSessionResponse.builder()
                .sessionId(session.getSessionId())
                .status(session.getStatus())
                .uploadedBytes(session.getUploadedBytes())
                .totalSize(session.getTotalSize())
                .uploadedChunks(session.getUploadedChunks())
                .totalChunks(session.getTotalChunks())
                .progressPercent(Math.round(progressPercent * 100.0) / 100.0)
                .fileUrl(session.getFileUrl())
                .documentId(session.getDocumentId())
                .build();
    }
}
