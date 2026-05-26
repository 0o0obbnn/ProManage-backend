package com.promanage.service.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 上传会话响应
 * <p>
 * 返回上传会话的状态、进度和结果信息
 * </p>
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "上传会话响应")
public class UploadSessionResponse {

    @Schema(description = "会话唯一标识符", example = "550e8400-e29b-41d4-a716-446655440000")
    private String sessionId;

    @Schema(description = "会话状态 (PENDING/UPLOADING/COMPLETED/FAILED/EXPIRED)", example = "UPLOADING")
    private String status;

    @Schema(description = "已上传字节数", example = "5242880")
    private Long uploadedBytes;

    @Schema(description = "文件总大小（字节）", example = "10485760")
    private Long totalSize;

    @Schema(description = "已上传块数", example = "1")
    private Integer uploadedChunks;

    @Schema(description = "总块数", example = "2")
    private Integer totalChunks;

    @Schema(description = "上传进度百分比", example = "50.0")
    private Double progressPercent;

    @Schema(description = "最终文件URL", example = "docs/uuid-string")
    private String fileUrl;

    @Schema(description = "关联的文档ID", example = "1")
    private Long documentId;
}
