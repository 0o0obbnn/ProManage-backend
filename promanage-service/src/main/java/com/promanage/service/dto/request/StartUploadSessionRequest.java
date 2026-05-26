package com.promanage.service.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import lombok.Data;

/**
 * 开始上传会话请求
 * <p>
 * 用于初始化可恢复分片上传会话
 * </p>
 */
@Data
@Schema(description = "开始上传会话请求")
public class StartUploadSessionRequest {

    @NotNull(message = "项目ID不能为空")
    @Schema(description = "所属项目ID", example = "1", requiredMode = Schema.RequiredMode.REQUIRED)
    private Long projectId;

    @NotBlank(message = "文件名不能为空")
    @Schema(description = "文件原始名称", example = "design_doc.pdf", requiredMode = Schema.RequiredMode.REQUIRED)
    private String fileName;

    @Schema(description = "文件MIME类型", example = "application/pdf")
    private String contentType;

    @NotNull(message = "文件总大小不能为空")
    @Positive(message = "文件总大小必须大于0")
    @Schema(description = "文件总大小（字节）", example = "10485760", requiredMode = Schema.RequiredMode.REQUIRED)
    private Long totalSize;

    @NotNull(message = "分块大小不能为空")
    @Positive(message = "分块大小必须大于0")
    @Schema(description = "每块大小（字节）", example = "5242880", requiredMode = Schema.RequiredMode.REQUIRED)
    private Long chunkSize;

    @Schema(description = "文档标题", example = "设计文档")
    private String title;

    @Schema(description = "文档描述", example = "产品设计方案")
    private String description;

    @Schema(description = "文件夹ID", example = "0")
    private Long folderId;
}
