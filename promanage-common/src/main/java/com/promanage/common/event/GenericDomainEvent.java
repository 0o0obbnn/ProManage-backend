package com.promanage.common.event;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * 通用领域事件（ADR0005）
 * <p>
 * 用于反序列化未在 {@code EventTypeRegistry} 注册的事件类型。继承 {@link DomainEvent}，
 * 字段非 final + 无参构造，Jackson 可从 outbox payload JSON 直接还原。
 * </p>
 * <p>
 * 业务代码应优先定义具体 DomainEvent 子类并注册到 {@code EventTypeRegistry}；
 * 此类型作为兜底，保证投递器不丢未注册事件。
 * </p>
 *
 * @author ProManage Team
 */
@Getter
@Setter
@NoArgsConstructor
public class GenericDomainEvent extends DomainEvent {

    private static final long serialVersionUID = 1L;

    public GenericDomainEvent(final String aggregateType, final Long aggregateId, final String eventType) {
        super(aggregateType, aggregateId, eventType);
    }
}
