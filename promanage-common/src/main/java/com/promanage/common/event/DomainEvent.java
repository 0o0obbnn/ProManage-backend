package com.promanage.common.event;

import com.fasterxml.jackson.annotation.JsonAutoDetect;
import lombok.Getter;
import lombok.Setter;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.UUID;

/**
 * 领域事件基类（ADR0005）
 * <p>
 * 业务状态变更发布领域事件，事件与业务数据同事务写入 tb_event_outbox，
 * 由独立投递器异步分发给消费者（通知/审计/时间线…）。
 * </p>
 * <p>
 * 子类只需携带业务载荷（聚合ID、变更内容），元数据（eventId/eventType/occurredAt）
 * 由本基类自动生成。字段非 final 以便 Jackson 反序列化（投递器从 outbox payload 还原事件）。
 * </p>
 *
 * @author ProManage Team
 */
@Getter
@Setter
@JsonAutoDetect(fieldVisibility = JsonAutoDetect.Visibility.ANY)
public abstract class DomainEvent implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 全局唯一事件ID（UUID）
     */
    private String eventId;

    /**
     * 聚合类型（如 ChangeRequest / Task / Document）
     */
    private String aggregateType;

    /**
     * 聚合ID
     */
    private Long aggregateId;

    /**
     * 事件类型（如 change.approved / task.created）
     */
    private String eventType;

    /**
     * 事件发生时间
     */
    private LocalDateTime occurredAt;

    /**
     * 租户ID（组织），可选；由发布方按上下文填充
     */
    private Long organizationId;

    protected DomainEvent() {
        // Jackson 反序列化需要无参构造
    }

    protected DomainEvent(final String aggregateType, final Long aggregateId, final String eventType) {
        this.eventId = UUID.randomUUID().toString();
        this.aggregateType = aggregateType;
        this.aggregateId = aggregateId;
        this.eventType = eventType;
        this.occurredAt = LocalDateTime.now();
    }

    /**
     * 设置租户ID（链式）。
     */
    public DomainEvent withOrganizationId(final Long organizationId) {
        this.organizationId = organizationId;
        return this;
    }
}
