package com.promanage.service.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * 编辑会话响应
 * <p>
 * 返回编辑会话的状态、版本信息和冲突检测结果
 * </p>
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "编辑会话响应")
public class EditSessionResponse {

    @Schema(description = "会话唯一标识符", example = "550e8400-e29b-41d4-a716-446655440000")
    private String sessionId;

    @Schema(description = "关联文档ID", example = "1")
    private Long documentId;

    @Schema(description = "所属项目ID", example = "1")
    private Long projectId;

    @Schema(description = "编辑者用户ID", example = "1")
    private Long editorId;

    @Schema(description = "会话状态 (ACTIVE/EXPIRED/CLOSED)", example = "ACTIVE")
    private String status;

    @Schema(description = "会话开始时文档版本号", example = "1")
    private Long baseVersion;

    @Schema(description = "当前文档版本号", example = "1")
    private Long currentVersion;

    @Schema(description = "是否存在版本冲突", example = "false")
    private Boolean hasConflict;

    @Schema(description = "最后心跳时间", example = "2025-09-30 10:05:00")
    private LocalDateTime lastHeartbeatAt;

    @Schema(description = "会话开始时间", example = "2025-09-30 10:00:00")
    private LocalDateTime startedAt;

    @Schema(description = "会话结束时间", example = "2025-09-30 10:30:00")
    private LocalDateTime endedAt;
}
