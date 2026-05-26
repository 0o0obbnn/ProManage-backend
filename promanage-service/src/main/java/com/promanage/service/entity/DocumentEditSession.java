package com.promanage.service.entity;

import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableName;
import com.promanage.common.entity.BaseEntity;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

/**
 * 文档编辑会话实体类
 * <p>
 * 存储文档在线编辑会话的元数据，包括锁状态、心跳信息、版本冲突检测等。
 * 支持多人协作编辑时的会话管理和冲突检测。
 * </p>
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("tb_document_edit_sessions")
@Schema(description = "文档编辑会话实体")
public class DocumentEditSession extends BaseEntity {

    private static final long serialVersionUID = 1L;

    /**
     * 会话唯一标识符（UUID）
     */
    @TableField("session_id")
    @Schema(description = "会话唯一标识符", example = "550e8400-e29b-41d4-a716-446655440000")
    private String sessionId;

    /**
     * 关联文档ID
     */
    @TableField("document_id")
    @Schema(description = "关联文档ID", example = "1")
    private Long documentId;

    /**
     * 所属项目ID
     */
    @TableField("project_id")
    @Schema(description = "所属项目ID", example = "1")
    private Long projectId;

    /**
     * 编辑者用户ID
     */
    @TableField("editor_id")
    @Schema(description = "编辑者用户ID", example = "1")
    private Long editorId;

    /**
     * 会话状态
     * <ul>
     *   <li>ACTIVE - 编辑中</li>
     *   <li>EXPIRED - 已过期（心跳超时）</li>
     *   <li>CLOSED - 已关闭（正常结束）</li>
     * </ul>
     */
    @TableField("status")
    @Schema(description = "会话状态 (ACTIVE/EXPIRED/CLOSED)", example = "ACTIVE")
    private String status;

    /**
     * 会话开始时文档版本号（乐观锁版本，用于冲突检测）
     */
    @TableField("base_version")
    @Schema(description = "会话开始时文档版本号", example = "1")
    private Long baseVersion;

    /**
     * 当前文档版本号
     */
    @TableField("current_version")
    @Schema(description = "当前文档版本号", example = "1")
    private Long currentVersion;

    /**
     * 是否存在版本冲突
     */
    @TableField("has_conflict")
    @Schema(description = "是否存在版本冲突", example = "false")
    private Boolean hasConflict;

    /**
     * 最后心跳时间
     */
    @TableField("last_heartbeat_at")
    @Schema(description = "最后心跳时间", example = "2025-09-30 10:05:00")
    private LocalDateTime lastHeartbeatAt;

    /**
     * 会话开始时间
     */
    @TableField("started_at")
    @Schema(description = "会话开始时间", example = "2025-09-30 10:00:00")
    private LocalDateTime startedAt;

    /**
     * 会话结束时间
     */
    @TableField("ended_at")
    @Schema(description = "会话结束时间", example = "2025-09-30 10:30:00")
    private LocalDateTime endedAt;
}
