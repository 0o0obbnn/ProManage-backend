package com.promanage.service.event;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.promanage.common.event.DomainEvent;
import com.promanage.service.entity.EventOutbox;
import com.promanage.service.mapper.EventOutboxMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * Outbox 事件写入器（ADR0005）
 * <p>
 * 监听领域事件，在事务提交前（{@link TransactionPhase#BEFORE_COMMIT}）将事件序列化写入
 * tb_event_outbox。由于监听器与业务方法共享同一事务，业务回滚时本写入也回滚，
 * 保证「业务提交则事件入库；业务回滚则事件不入库」。
 * </p>
 *
 * @author ProManage Team
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class OutboxEventWriter {

    private static final int STATUS_PENDING = 0;

    private final EventOutboxMapper eventOutboxMapper;
    private final ObjectMapper objectMapper;

    /**
     * 同事务写入 outbox（BEFORE_COMMIT 阶段）。
     * <p>
     * 若不在事务上下文，BEFORE_COMMIT 监听器不会触发（事件丢失风险），
     * 因此调用方（DomainEventPublisher）须在事务内发布事件。
     * </p>
     */
    @TransactionalEventListener(phase = TransactionPhase.BEFORE_COMMIT)
    public void onDomainEvent(final DomainEvent event) {
        final EventOutbox outbox = new EventOutbox()
                .setEventId(event.getEventId())
                .setAggregateType(event.getAggregateType())
                .setAggregateId(event.getAggregateId())
                .setEventType(event.getEventType())
                .setPayload(serializePayload(event))
                .setStatus(STATUS_PENDING)
                .setRetryCount(0)
                .setOrganizationId(event.getOrganizationId() != null ? event.getOrganizationId() : 1L);
        eventOutboxMapper.insert(outbox);
        log.debug("事件已写入 outbox: eventId={}, type={}", event.getEventId(), event.getEventType());
    }

    private String serializePayload(final DomainEvent event) {
        try {
            return objectMapper.writeValueAsString(event);
        } catch (JsonProcessingException e) {
            // 序列化失败不应静默——抛出使事务回滚，避免写入不可消费的事件
            throw new IllegalStateException("领域事件序列化失败: " + event.getEventId(), e);
        }
    }
}
