package com.promanage.service.event;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.promanage.common.event.DomainEvent;
import com.promanage.service.entity.EventOutbox;
import com.promanage.service.mapper.EventOutboxMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * OutboxEventWriter 单元测试（M0-09）
 * <p>
 * 验证领域事件被序列化并写入 outbox：载荷可反序列化、字段映射正确、
 * 序列化失败抛异常使事务回滚。
 * </p>
 */
@ExtendWith(MockitoExtension.class)
class OutboxEventWriterTest {

    @Mock
    private EventOutboxMapper eventOutboxMapper;

    @Mock
    private ObjectMapper objectMapper;

    @InjectMocks
    private OutboxEventWriter writer;

    /** 测试用具体领域事件 */
    static class TestChangedEvent extends DomainEvent {
        private final String detail;

        TestChangedEvent(Long aggregateId, String detail) {
            super("TestAgg", aggregateId, "test.changed");
            this.detail = detail;
        }

        public String getDetail() {
            return detail;
        }
    }

    @Test
    @DisplayName("领域事件应序列化并写入 outbox，字段映射正确")
    void shouldSerializeAndInsertIntoOutbox() throws Exception {
        TestChangedEvent event = new TestChangedEvent(42L, "hello");
        event.withOrganizationId(7L);
        String json = "{\"eventType\":\"test.changed\",\"detail\":\"hello\"}";
        when(objectMapper.writeValueAsString(event)).thenReturn(json);

        writer.onDomainEvent(event);

        ArgumentCaptor<EventOutbox> captor = ArgumentCaptor.forClass(EventOutbox.class);
        verify(eventOutboxMapper).insert(captor.capture());

        EventOutbox saved = captor.getValue();
        assertEquals(event.getEventId(), saved.getEventId());
        assertEquals("TestAgg", saved.getAggregateType());
        assertEquals(42L, saved.getAggregateId());
        assertEquals("test.changed", saved.getEventType());
        assertEquals(json, saved.getPayload());
        assertEquals(0, saved.getStatus(), "新事件状态应为 0(待投递)");
        assertEquals(0, saved.getRetryCount());
        assertEquals(7L, saved.getOrganizationId());
    }

    @Test
    @DisplayName("organizationId 为 null 时默认填充 1")
    void shouldDefaultOrganizationIdWhenNull() throws Exception {
        TestChangedEvent event = new TestChangedEvent(1L, "x");
        when(objectMapper.writeValueAsString(event)).thenReturn("{}");

        writer.onDomainEvent(event);

        ArgumentCaptor<EventOutbox> captor = ArgumentCaptor.forClass(EventOutbox.class);
        verify(eventOutboxMapper).insert(captor.capture());
        assertEquals(1L, captor.getValue().getOrganizationId(), "organizationId 缺省应为 1");
    }

    @Test
    @DisplayName("序列化失败应抛异常（使事务回滚，不写入不可消费的事件）")
    void shouldThrowOnSerializationFailure() throws Exception {
        TestChangedEvent event = new TestChangedEvent(1L, "x");
        when(objectMapper.writeValueAsString(event))
                .thenThrow(new com.fasterxml.jackson.core.JsonProcessingException("boom") {
                });

        assertThrows(IllegalStateException.class, () -> writer.onDomainEvent(event));
        // 序列化失败不应写入 outbox
        verify(eventOutboxMapper, org.mockito.Mockito.never()).insert(any(EventOutbox.class));
    }

    @Test
    @DisplayName("事件载荷 JSON 可被反序列化回事件（载荷完整性）")
    void payloadShouldBeDeserializable() throws Exception {
        TestChangedEvent event = new TestChangedEvent(99L, "world");
        // 用真实 ObjectMapper（注册 jsr310 以支持 LocalDateTime）
        ObjectMapper realMapper = new ObjectMapper().findAndRegisterModules();
        String payload = realMapper.writeValueAsString(event);

        // 用真实 ObjectMapper 反序列化，断言关键字段可还原
        JsonNode node = realMapper.readTree(payload);
        assertEquals("test.changed", node.get("eventType").asText());
        assertEquals("TestAgg", node.get("aggregateType").asText());
        assertEquals(99, node.get("aggregateId").asLong());
        assertEquals("world", node.get("detail").asText());
        assertNotNull(node.get("eventId").asText());
        assertNotNull(node.get("occurredAt"));
    }
}
