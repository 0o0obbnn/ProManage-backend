package com.promanage.service.event;

import com.promanage.common.event.DomainEvent;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.verify;

/**
 * DomainEventPublisher 单元测试（M0-09）
 */
@ExtendWith(MockitoExtension.class)
class DomainEventPublisherTest {

    @Mock
    private ApplicationEventPublisher applicationEventPublisher;

    @InjectMocks
    private DomainEventPublisher publisher;

    static class TestEvent extends DomainEvent {
        TestEvent(Long id) {
            super("Task", id, "task.created");
        }
    }

    @Test
    @DisplayName("publish 应委托给 ApplicationEventPublisher 发布事件")
    void publishShouldDelegateToApplicationEventPublisher() {
        TestEvent event = new TestEvent(1L);

        publisher.publish(event);

        ArgumentCaptor<DomainEvent> captor = ArgumentCaptor.forClass(DomainEvent.class);
        verify(applicationEventPublisher).publishEvent(captor.capture());
        assertEquals(event, captor.getValue());
    }

    @Test
    @DisplayName("publish null 事件应抛 IllegalArgumentException")
    void publishNullShouldThrow() {
        assertThrows(IllegalArgumentException.class, () -> publisher.publish(null));
    }

    @Test
    @DisplayName("withOrganizationId 链式设置后事件携带 organizationId")
    void shouldSupportOrganizationIdChaining() {
        TestEvent event = new TestEvent(2L);
        event.withOrganizationId(5L);

        assertEquals(5L, event.getOrganizationId());
    }
}
