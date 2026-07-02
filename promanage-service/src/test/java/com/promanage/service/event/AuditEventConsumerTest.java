package com.promanage.service.event;

import com.promanage.common.event.ChangeApprovedEvent;
import com.promanage.common.event.DomainEvent;
import com.promanage.common.event.GenericDomainEvent;
import com.promanage.service.IAuditLogService;
import com.promanage.service.entity.AuditLog;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.verify;

/**
 * AuditEventConsumer 单元测试（F1）
 * <p>
 * 验证「领域事件 → 审计日志」链路：消费者将事件落库为审计日志，
 * action/resourceType/resourceId/actorType 正确，且 supports() 对任意类型恒为 true。
 * </p>
 */
@ExtendWith(MockitoExtension.class)
class AuditEventConsumerTest {

    @Mock
    private IAuditLogService auditLogService;

    @InjectMocks
    private AuditEventConsumer consumer;

    @Test
    @DisplayName("consume: ChangeApprovedEvent → 写审计日志，字段正确")
    void consume_changeApprovedEvent_writesAuditLog() {
        ChangeApprovedEvent event = new ChangeApprovedEvent(100L, 2L, 3L, "升级数据库", 7L);
        event.withOrganizationId(1L);

        consumer.consume(event);

        ArgumentCaptor<AuditLog> captor = ArgumentCaptor.forClass(AuditLog.class);
        verify(auditLogService).save(captor.capture());

        AuditLog logEntry = captor.getValue();
        assertEquals("change.approved", logEntry.getAction());
        assertEquals("ChangeRequest", logEntry.getResourceType());
        assertEquals("100", logEntry.getResourceId());
        assertEquals("SUCCESS", logEntry.getResult());
        assertEquals("SYSTEM", logEntry.getActorType());
        assertEquals(1L, logEntry.getOrganizationId());
        assertEquals(event.getOccurredAt(), logEntry.getOccurredAt());
    }

    @Test
    @DisplayName("consume: 任意事件类型 → 均写审计日志")
    void consume_anyEvent_writesAuditLog() {
        GenericDomainEvent event = new GenericDomainEvent("Task", 55L, "task.created");
        event.withOrganizationId(9L);

        consumer.consume(event);

        ArgumentCaptor<AuditLog> captor = ArgumentCaptor.forClass(AuditLog.class);
        verify(auditLogService).save(captor.capture());

        AuditLog logEntry = captor.getValue();
        assertEquals("task.created", logEntry.getAction());
        assertEquals("Task", logEntry.getResourceType());
        assertEquals("55", logEntry.getResourceId());
        assertEquals("SUCCESS", logEntry.getResult());
        assertEquals("SYSTEM", logEntry.getActorType());
    }

    @Test
    @DisplayName("consume: organizationId 为 null 时仍正常记录")
    void consume_nullOrganization_writesAuditLog() {
        DomainEvent event = new GenericDomainEvent("Project", 1L, "project.created");

        consumer.consume(event);

        ArgumentCaptor<AuditLog> captor = ArgumentCaptor.forClass(AuditLog.class);
        verify(auditLogService).save(captor.capture());
        assertEquals("project.created", captor.getValue().getAction());
    }

    @Test
    @DisplayName("supports: 对任意 eventType 恒为 true")
    void supports_alwaysTrue() {
        assertEquals(true, consumer.supports("change.approved"));
        assertEquals(true, consumer.supports("task.created"));
        assertEquals(true, consumer.supports("any.unknown.type"));
        assertEquals(true, consumer.supports(null));
    }

    @Test
    @DisplayName("consumerName: 返回 audit-service")
    void consumerName() {
        assertEquals("audit-service", consumer.consumerName());
    }

    @Test
    @DisplayName("consume: occurredAt 取自事件，非消费者当前时间")
    void consume_occurredAtFromEvent() {
        ChangeApprovedEvent event = new ChangeApprovedEvent(1L, 2L, 3L, "t", 4L);
        LocalDateTime eventTime = event.getOccurredAt();

        consumer.consume(event);

        ArgumentCaptor<AuditLog> captor = ArgumentCaptor.forClass(AuditLog.class);
        verify(auditLogService).save(captor.capture());
        assertEquals(eventTime, captor.getValue().getOccurredAt());
    }
}
