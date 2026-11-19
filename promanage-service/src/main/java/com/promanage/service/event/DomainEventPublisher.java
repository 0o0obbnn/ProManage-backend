package com.promanage.service.event;

import com.promanage.common.event.DomainEvent;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;

/**
 * 领域事件发布器（ADR0005）
 * <p>
 * 业务 service 通过本组件发布领域事件。事件经 Spring {@link ApplicationEventPublisher}
 * 发布为应用内事件，由 {@link OutboxEventWriter} 在事务提交前（BEFORE_COMMIT）同事务
 * 写入 tb_event_outbox，保证业务回滚则事件不入库。
 * </p>
 * <p>
 * 用法：
 * <pre>{@code
 * publisher.publish(new ChangeApprovedEvent(changeRequest.getId(), approverId));
 * }</pre>
 * </p>
 *
 * @author ProManage Team
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class DomainEventPublisher {

    private final ApplicationEventPublisher applicationEventPublisher;

    /**
     * 发布领域事件。
     * <p>
     * 必须在事务内调用，事件才会被同事务写入 outbox。
     * 事务外调用将抛出 IllegalStateException（事件无法保证一致性）。
     * </p>
     *
     * @param event 领域事件
     */
    public void publish(final DomainEvent event) {
        if (event == null) {
            throw new IllegalArgumentException("领域事件不能为 null");
        }
        log.debug("发布领域事件: type={}, aggregate={}/{}, eventId={}",
                event.getEventType(), event.getAggregateType(), event.getAggregateId(), event.getEventId());
        applicationEventPublisher.publishEvent(event);
    }
}
