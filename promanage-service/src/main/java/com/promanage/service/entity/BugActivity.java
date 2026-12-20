package com.promanage.service.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 缺陷活动记录实体（P0-2 / V2.0.17）。
 * <p>
 * 只追加的事件日志（状态变更/评论/指派）。不继承 BaseEntity：无逻辑删除、无乐观锁、
 * 无 updater——事件一经记录不可改。
 * </p>
 *
 * @author ProManage Team
 * @since M1-08
 */
@Data
@TableName("tb_bug_activity")
@Schema(description = "缺陷活动记录")
public class BugActivity implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.AUTO)
    private Long id;

    @TableField("bug_id")
    @Schema(description = "关联缺陷ID")
    private Long bugId;

    @TableField("action")
    @Schema(description = "动作: STATUS_CHANGE/COMMENT/ASSIGN")
    private String action;

    @TableField("from_value")
    @Schema(description = "变更前值")
    private String fromValue;

    @TableField("to_value")
    @Schema(description = "变更后值")
    private String toValue;

    @TableField("comment")
    @Schema(description = "备注")
    private String comment;

    @TableField("actor_id")
    @Schema(description = "操作人ID")
    private Long actorId;

    @TableField("organization_id")
    @Schema(description = "组织ID（租户）")
    private Long organizationId;

    @TableField("created_at")
    @Schema(description = "记录时间")
    private LocalDateTime createdAt;
}
