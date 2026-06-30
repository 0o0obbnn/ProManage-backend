package com.promanage.service.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 事件 Outbox 实体（ADR0005）
 * <p>
 * 领域事件与业务数据同事务写入此表，由独立投递器异步分发。
 * 不继承 {@code BaseEntity}：outbox 为基础设施表，无逻辑删除/乐观锁/审计人字段。
 * </p>
 *
 * @author ProManage Team
 */
@Data
@Accessors(chain = true)
@TableName("tb_event_outbox")
public class EventOutbox implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 主键ID
     */
    @TableId(type = IdType.AUTO)
    private Long id;

    /**
     * 全局唯一事件ID（UUID）
     */
    @TableField("event_id")
    private String eventId;

    /**
     * 聚合类型（如 ChangeRequest）
     */
    @TableField("aggregate_type")
    private String aggregateType;

    /**
     * 聚合ID
     */
    @TableField("aggregate_id")
    private Long aggregateId;

    /**
     * 事件类型（如 change.approved）
     */
    @TableField("event_type")
    private String eventType;

    /**
     * 事件载荷（JSON）
     */
    @TableField("payload")
    private String payload;

    /**
     * 投递状态：0待投递 1已投递 2失败
     */
    @TableField("status")
    private Integer status;

    /**
     * 重试次数
     */
    @TableField("retry_count")
    private Integer retryCount;

    /**
     * 下次重试时间
     */
    @TableField("next_retry_at")
    private LocalDateTime nextRetryAt;

    /**
     * 租户ID（组织）
     */
    @TableField("organization_id")
    private Long organizationId;

    /**
     * 创建时间
     */
    @TableField("created_at")
    private LocalDateTime createdAt;

    /**
     * 更新时间
     */
    @TableField("updated_at")
    private LocalDateTime updatedAt;
}
