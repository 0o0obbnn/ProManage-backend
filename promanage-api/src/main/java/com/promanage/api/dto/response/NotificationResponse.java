package com.promanage.api.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * 通知响应DTO
 *
 * @author ProManage Team
 * @since 2025-10-09
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "通知响应")
public class NotificationResponse {

    @Schema(description = "通知ID", example = "1")
    private Long id;

    @Schema(description = "接收者ID", example = "1")
    private Long userId;

    @Schema(description = "通知类型 (system, task, document, change, comment, mention)", example = "task")
    private String type;

    @Schema(description = "通知标题", example = "新任务指派")
    private String title;

    @Schema(description = "通知内容", example = "您有一个新任务：实现用户登录")
    private String content;

    @Schema(description = "相关资源ID", example = "100")
    private Long relatedId;

    @Schema(description = "相关资源类型", example = "task")
    private String relatedType;

    @Schema(description = "是否已读", example = "false")
    private Boolean isRead;

    @Schema(description = "读取时间")
    private LocalDateTime readTime;

    @Schema(description = "发送者ID (可选)", example = "2")
    private Long senderId;

    @Schema(description = "发送者姓名 (可选)", example = "管理员")
    private String senderName;

    @Schema(description = "创建时间")
    private LocalDateTime createTime;
}
