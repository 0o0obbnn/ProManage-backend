package com.promanage.service.entity;

import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableName;
import com.promanage.common.entity.BaseEntity;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 文档上传会话实体类
 * <p>
 * 存储可恢复上传会话的元数据，包括总大小、块大小、已上传字节数、块数量等信息。
 * 支持大文件分片上传和断点续传。
 * </p>
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("tb_document_upload_sessions")
@Schema(description = "文档上传会话实体")
public class DocumentUploadSession extends BaseEntity {

    private static final long serialVersionUID = 1L;

    /**
     * 会话唯一标识符（UUID）
     */
    @TableField("session_id")
    @Schema(description = "会话唯一标识符", example = "550e8400-e29b-41d4-a716-446655440000")
    private String sessionId;

    /**
     * 所属项目ID
     */
    @TableField("project_id")
    @Schema(description = "所属项目ID", example = "1")
    private Long projectId;

    /**
     * 上传人ID
     */
    @TableField("uploader_id")
    @Schema(description = "上传人ID", example = "1")
    private Long uploaderId;

    /**
     * 文件原始名称
     */
    @TableField("file_name")
    @Schema(description = "文件原始名称", example = "design_doc.pdf")
    private String fileName;

    /**
     * 文件MIME类型
     */
    @TableField("content_type")
    @Schema(description = "文件MIME类型", example = "application/pdf")
    private String contentType;

    /**
     * 文件总大小（字节）
     */
    @TableField("total_size")
    @Schema(description = "文件总大小（字节）", example = "10485760")
    private Long totalSize;

    /**
     * 每块大小（字节）
     */
    @TableField("chunk_size")
    @Schema(description = "每块大小（字节）", example = "5242880")
    private Long chunkSize;

    /**
     * 已上传字节数
     */
    @TableField("uploaded_bytes")
    @Schema(description = "已上传字节数", example = "5242880")
    private Long uploadedBytes;

    /**
     * 总块数
     */
    @TableField("total_chunks")
    @Schema(description = "总块数", example = "2")
    private Integer totalChunks;

    /**
     * 已上传块数
     */
    @TableField("uploaded_chunks")
    @Schema(description = "已上传块数", example = "1")
    private Integer uploadedChunks;

    /**
     * 会话状态
     * <ul>
     *   <li>PENDING - 等待上传</li>
     *   <li>UPLOADING - 上传中</li>
     *   <li>COMPLETED - 已完成</li>
     *   <li>FAILED - 失败</li>
     *   <li>EXPIRED - 已过期</li>
     * </ul>
     */
    @TableField("status")
    @Schema(description = "会话状态 (PENDING/UPLOADING/COMPLETED/FAILED/EXPIRED)", example = "UPLOADING")
    private String status;

    /**
     * 临时存储路径（块文件存储目录）
     */
    @TableField("temp_storage_path")
    @Schema(description = "临时存储路径", example = "/tmp/uploads/session-xxx")
    private String tempStoragePath;

    /**
     * 最终文件URL（完成后填充）
     */
    @TableField("file_url")
    @Schema(description = "最终文件URL", example = "docs/uuid-string")
    private String fileUrl;

    /**
     * 关联的文档ID（完成后填充）
     */
    @TableField("document_id")
    @Schema(description = "关联的文档ID", example = "1")
    private Long documentId;

    /**
     * 文件夹ID
     */
    @TableField("folder_id")
    @Schema(description = "文件夹ID", example = "0")
    private Long folderId;

    /**
     * 文档标题
     */
    @TableField("title")
    @Schema(description = "文档标题", example = "设计文档")
    private String title;

    /**
     * 文档描述
     */
    @TableField("description")
    @Schema(description = "文档描述", example = "产品设计方案")
    private String description;
}
