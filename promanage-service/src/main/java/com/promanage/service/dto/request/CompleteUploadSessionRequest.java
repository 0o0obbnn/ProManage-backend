package com.promanage.service.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

/**
 * 完成上传会话请求
 * <p>
 * 用于完成可恢复分片上传会话，组装所有分块并创建文档记录
 * </p>
 */
@Data
@Schema(description = "完成上传会话请求")
public class CompleteUploadSessionRequest {

    @NotBlank(message = "会话ID不能为空")
    @Schema(description = "会话唯一标识符", example = "550e8400-e29b-41d4-a716-446655440000", requiredMode = Schema.RequiredMode.REQUIRED)
    private String sessionId;
}
