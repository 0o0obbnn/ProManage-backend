package com.promanage.service.event;

import com.promanage.common.event.DomainEvent;
import com.promanage.service.IAuditLogService;
import com.promanage.service.entity.AuditLog;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/**
 * 审计事件消费者（ADR0005 / F1）
 * <p>
 * 订阅全部领域事件，将事件落库为审计日志（actor=SYSTEM）。
 * 审计是只增事件流的天然消费者：supports() 恒为 true，对任意事件类型记录一笔。
 * 消费幂等由 {@link OutboxRelay} 通过 {@code (eventId, "audit-service")} 去重保证。
 * </p>
 *
 * @author ProManage Team
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class AuditEventConsumer implements EventConsumer {

    private final IAuditLogService auditLogService;

    @Override
    public String consumerName() {
        return "audit-service";
    }

    @Override
    public boolean supports(String eventType) {
        // 审计消费所有事件类型
        return true;
    }

    @Override
    public void consume(final DomainEvent event) {
        log.info("消费领域事件 → 记录审计日志: type={}, aggregate={}/{}",
                event.getEventType(), event.getAggregateType(), event.getAggregateId());

        final AuditLog logEntry = new AuditLog();
        logEntry.setAction(event.getEventType());
        logEntry.setResourceType(event.getAggregateType());
        logEntry.setResourceId(String.valueOf(event.getAggregateId()));
        logEntry.setResult("SUCCESS");
        logEntry.setOccurredAt(event.getOccurredAt());
        logEntry.setOrganizationId(event.getOrganizationId());
        logEntry.setActorType("SYSTEM");

        auditLogService.save(logEntry);
    }
}
