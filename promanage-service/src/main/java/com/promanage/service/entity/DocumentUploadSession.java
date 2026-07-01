package com.promanage.service.entity;

import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableName;
import com.promanage.common.entity.BaseEntity;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 文档分片上传会话实体（P0-1 / V2.0.14）。
 * <p>大文件断点续传会话。status: 0进行中 1完成 2取消。uploaded_chunks 为 JSON 文本。</p>
 *
 * @author ProManage Team
 * @since M1-06
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("tb_document_upload_session")
@Schema(description = "文档上传会话")
public class DocumentUploadSession extends BaseEntity {

    private static final long serialVersionUID = 1L;

    @TableField("upload_id")
    @Schema(description = "上传会话唯一标识", example = "upload-uuid-123")
    private String uploadId;

    @TableField("project_id")
    @Schema(description = "所属项目ID", example = "1")
    private Long projectId;

    @TableField("file_name")
    @Schema(description = "文件名", example = "report.pdf")
    private String fileName;

    @TableField("file_size")
    @Schema(description = "文件总大小(字节)", example = "1048576")
    private Long fileSize;

    @TableField("chunk_size")
    @Schema(description = "分片大小(字节)", example = "5242880")
    private Integer chunkSize;

    @TableField("uploaded_chunks")
    @Schema(description = "已上传分片索引(JSON)")
    private String uploadedChunks;

    @TableField("status")
    @Schema(description = "状态: 0进行中 1完成 2取消", example = "0")
    private Integer status;

    @TableField("storage_key")
    @Schema(description = "对象存储 key", example = "docs/2026/report.pdf")
    private String storageKey;

    @TableField("user_id")
    @Schema(description = "上传用户ID", example = "1")
    private Long userId;

    @TableField("organization_id")
    @Schema(description = "组织ID（租户）", example = "1")
    private Long organizationId;
}
