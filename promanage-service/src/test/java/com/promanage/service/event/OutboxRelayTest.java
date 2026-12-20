package com.promanage.service.event;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.promanage.common.event.DomainEvent;
import com.promanage.common.event.GenericDomainEvent;
import com.promanage.service.entity.EventConsumed;
import com.promanage.service.entity.EventOutbox;
import com.promanage.service.mapper.EventConsumedMapper;
import com.promanage.service.mapper.EventOutboxMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * OutboxRelay 投递器与幂等消费测试（M0-10）
 */
@ExtendWith(MockitoExtension.class)
class OutboxRelayTest {

    @Mock
    private EventOutboxMapper eventOutboxMapper;

    @Mock
    private EventConsumedMapper eventConsumedMapper;

    @Mock
    private EventConsumer consumer;

    @InjectMocks
    private OutboxRelay relay;

    private final ObjectMapper objectMapper = new ObjectMapper().findAndRegisterModules();

    @BeforeEach
    void setUp() {
        // 用真实 ObjectMapper 替换 @Mock，构造手动 relay
        relay = new OutboxRelay(eventOutboxMapper, eventConsumedMapper, objectMapper, java.util.List.of(consumer));
    }

    @Test
    @DisplayName("验收点1: 待投递事件被投递并标记为 STATUS_DELIVERED")
    void pendingEventShouldBeDeliveredAndMarked() throws Exception {
        // 构造一个待投递事件
        EventOutbox outbox = new EventOutbox()
                .setEventId("evt-1")
                .setEventType("test.created")
                .setPayload("{\"eventType\":\"test.created\",\"aggregateType\":\"Task\",\"aggregateId\":1,\"eventId\":\"evt-1\"}");
        when(consumer.supports("test.created")).thenReturn(true);
        when(consumer.consumerName()).thenReturn("test-consumer");
        when(eventConsumedMapper.selectCount(any())).thenReturn(0L); // 未消费过

        relay.deliver(outbox);

        // 消费者被调用一次
        verify(consumer, times(1)).consume(any(DomainEvent.class));
        // 写入消费记录
        verify(eventConsumedMapper).insert(any(EventConsumed.class));
        // 标记为已投递
        ArgumentCaptor<EventOutbox> captor = ArgumentCaptor.forClass(EventOutbox.class);
        verify(eventOutboxMapper).updateById(captor.capture());
        assertEquals(OutboxRelay.STATUS_DELIVERED, captor.getValue().getStatus());
    }

    @Test
    @DisplayName("验收点2: 重复投递同事件，消费者只处理一次（幂等）")
    void duplicateDeliveryShouldBeIdempotent() throws Exception {
        when(consumer.supports("test.created")).thenReturn(true);
        when(consumer.consumerName()).thenReturn("test-consumer");
        when(eventConsumedMapper.selectCount(any())).thenReturn(1L); // 已消费过

        EventOutbox outbox = new EventOutbox()
                .setEventId("evt-dup")
                .setEventType("test.created")
                .setPayload("{\"eventType\":\"test.created\",\"aggregateId\":1}");

        relay.deliver(outbox);

        // 消费者不应再被调用（幂等跳过）
        verify(consumer, never()).consume(any());
        // 不再写入消费记录
        verify(eventConsumedMapper, never()).insert(any(EventConsumed.class));
        // 仍标记为已投递（投递本身成功）
        verify(eventOutboxMapper).updateById(any(EventOutbox.class));
    }

    @Test
    @DisplayName("验收点3: 消费者抛异常 → 进入重试（status 保持 PENDING, retry_count++, next_retry_at 设置）")
    void consumerFailureShouldTriggerRetry() throws Exception {
        when(consumer.supports("test.failing")).thenReturn(true);
        when(consumer.consumerName()).thenReturn("fail-consumer");
        when(eventConsumedMapper.selectCount(any())).thenReturn(0L);
        // 消费者抛异常
        org.mockito.Mockito.doThrow(new RuntimeException("consumer boom"))
                .when(consumer).consume(any());

        EventOutbox outbox = new EventOutbox()
                .setEventId("evt-fail")
                .setEventType("test.failing")
                .setRetryCount(0)
                .setPayload("{\"eventType\":\"test.failing\",\"aggregateId\":1}");

        // deliver 抛异常（投递失败）
        assertThrows(RuntimeException.class, () -> relay.deliver(outbox));

        // 退避重试处理
        relay.markFailedOrRetry(outbox, new RuntimeException("consumer boom"));

        ArgumentCaptor<EventOutbox> captor = ArgumentCaptor.forClass(EventOutbox.class);
        verify(eventOutboxMapper).updateById(captor.capture());
        EventOutbox updated = captor.getValue();
        assertEquals(OutboxRelay.STATUS_PENDING, updated.getStatus(), "失败应保持 PENDING 以便重试");
        assertEquals(1, updated.getRetryCount(), "retry_count 应递增");
        assertEquals(true, updated.getNextRetryAt() != null, "应设置 next_retry_at");
    }

    @Test
    @DisplayName("重试超过 MAX_RETRY 次后标记为 STATUS_FAILED")
    void shouldMarkFailedAfterMaxRetry() {
        EventOutbox outbox = new EventOutbox()
                .setEventId("evt-max")
                .setRetryCount(OutboxRelay.MAX_RETRY - 1); // 再失败一次即达上限

        relay.markFailedOrRetry(outbox, new RuntimeException("persistent failure"));

        ArgumentCaptor<EventOutbox> captor = ArgumentCaptor.forClass(EventOutbox.class);
        verify(eventOutboxMapper).updateById(captor.capture());
        assertEquals(OutboxRelay.STATUS_FAILED, captor.getValue().getStatus(), "超 maxRetry 应标记 FAILED");
        assertEquals(OutboxRelay.MAX_RETRY, captor.getValue().getRetryCount(), "retry_count 应达 MAX_RETRY");
    }

    @Test
    @DisplayName("deserialize 未注册类型应回退到 GenericDomainEvent")
    void deserializeUnregisteredTypeShouldFallbackToGeneric() throws Exception {
        EventOutbox outbox = new EventOutbox()
                .setEventType("unknown.type")
                .setPayload("{\"eventType\":\"unknown.type\",\"aggregateType\":\"X\",\"aggregateId\":5,\"eventId\":\"e-5\"}");

        DomainEvent event = relay.deserialize(outbox);

        assertEquals(GenericDomainEvent.class, event.getClass());
        assertEquals("unknown.type", event.getEventType());
        assertEquals("X", event.getAggregateType());
        assertEquals(5L, event.getAggregateId());
        assertEquals("e-5", event.getEventId());
    }

    @Test
    @DisplayName("退避时间应随重试次数指数增长")
    void backoffShouldGrowExponentially() {
        assertEquals(java.time.Duration.ofSeconds(2), relay.backoff(1));
        assertEquals(java.time.Duration.ofSeconds(4), relay.backoff(2));
        assertEquals(java.time.Duration.ofSeconds(8), relay.backoff(3));
        assertEquals(java.time.Duration.ofSeconds(300), relay.backoff(20), "退避上限 300 秒");
    }
}
