package com.promanage.service.event;

import com.promanage.common.event.DomainEvent;

/**
 * 事件消费者接口（ADR0005）
 * <p>
 * 消费者实现本接口并注册为 Spring Bean，{@link OutboxRelay} 会按 {@link #supports(String)}
 * 过滤后调用 {@link #consume(DomainEvent)}。消费幂等由 {@code OutboxRelay} 通过
 * (event_id, consumer) 在 tb_event_consumed 去重保证，消费者自身无需重复实现幂等。
 * </p>
 *
 * @author ProManage Team
 */
public interface EventConsumer {

    /**
     * 消费者标识（幂等去重的键之一，需全局唯一）。
     * 例如：{@code notification-service} / {@code audit-service}。
     */
    String consumerName();

    /**
     * 是否订阅该事件类型。
     *
     * @param eventType 事件类型（如 change.approved）
     * @return true 表示本消费者处理此事件类型
     */
    boolean supports(String eventType);

    /**
     * 处理事件。抛出异常视为消费失败（将触发重试）。
     *
     * @param event 领域事件
     * @throws Exception 消费失败
     */
    void consume(DomainEvent event) throws Exception;
}
