package com.promanage.service.entity;

import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableName;
import com.promanage.common.entity.BaseEntity;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

/**
 * 文档协同编辑会话实体（P0-1 / V2.0.13）。
 * <p>协同编辑会话，心跳维持在线状态。status: 1活跃 0结束。</p>
 *
 * @author ProManage Team
 * @since M1-06
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("tb_document_edit_session")
@Schema(description = "文档编辑会话")
public class DocumentEditSession extends BaseEntity {

    private static final long serialVersionUID = 1L;

    @TableField("document_id")
    @Schema(description = "关联文档ID", example = "1")
    private Long documentId;

    @TableField("user_id")
    @Schema(description = "编辑者用户ID", example = "1")
    private Long userId;

    @TableField("session_token")
    @Schema(description = "会话令牌", example = "abc123")
    private String sessionToken;

    @TableField("status")
    @Schema(description = "状态: 1活跃 0结束", example = "1")
    private Integer status;

    @TableField("last_heartbeat")
    @Schema(description = "最后心跳时间")
    private LocalDateTime lastHeartbeat;

    @TableField("organization_id")
    @Schema(description = "组织ID（租户）", example = "1")
    private Long organizationId;
}
