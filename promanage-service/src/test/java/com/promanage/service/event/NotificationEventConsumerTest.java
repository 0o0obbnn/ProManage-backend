package com.promanage.service.event;

import com.promanage.common.event.ChangeApprovedEvent;
import com.promanage.common.event.DomainEvent;
import com.promanage.common.event.GenericDomainEvent;
import com.promanage.service.INotificationService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

/**
 * NotificationEventConsumer 单元测试（F1）
 * <p>
 * 验证「审批通过 → 发通知」链路：消费者收到 ChangeApprovedEvent 后调用通知服务，
 * 参数正确；非 ChangeApprovedEvent 类型被忽略。
 * </p>
 */
@ExtendWith(MockitoExtension.class)
class NotificationEventConsumerTest {

    @Mock
    private INotificationService notificationService;

    @InjectMocks
    private NotificationEventConsumer consumer;

    @Test
    @DisplayName("consume: ChangeApprovedEvent → 调用 sendNotification 通知申请人")
    void consume_changeApprovedEvent_sendsNotification() {
        ChangeApprovedEvent event = new ChangeApprovedEvent(
                100L,  // changeRequestId
                2L,    // approverId
                3L,    // requesterId (接收通知者)
                "升级数据库到 v15",
                7L     // projectId
        );
        event.withOrganizationId(1L);

        consumer.consume(event);

        verify(notificationService).sendNotification(
                eq(3L),
                eq("CHANGE_APPROVED"),
                eq("变更已审批通过"),
                eq("您的变更申请「升级数据库到 v15」已审批通过"),
                eq(100L),
                eq("CHANGE_REQUEST"),
                eq(2L)
        );
    }

    @Test
    @DisplayName("consume: 非 ChangeApprovedEvent 类型 → 忽略，不调用通知服务")
    void consume_nonChangeApprovedEvent_isIgnored() {
        DomainEvent other = new GenericDomainEvent("Task", 1L, "task.created");

        consumer.consume(other);

        verify(notificationService, never()).sendNotification(any(), any(), any(), any(),
                any(), any(), any());
    }

    @Test
    @DisplayName("supports: 仅订阅 change.approved")
    void supports_onlyChangeApproved() {
        assertEquals(true, consumer.supports("change.approved"));
        assertEquals(false, consumer.supports("task.created"));
        assertEquals(false, consumer.supports(null));
    }

    @Test
    @DisplayName("consumerName: 返回 notification-service")
    void consumerName() {
        assertEquals("notification-service", consumer.consumerName());
    }

    @Test
    @DisplayName("consume: 验证通知内容含变更标题（ArgumentCaptor 精确断言）")
    void consume_notificationContentContainsTitle() {
        ChangeApprovedEvent event = new ChangeApprovedEvent(1L, 2L, 3L, "迁移到云服务", 7L);

        consumer.consume(event);

        ArgumentCaptor<String> contentCaptor = ArgumentCaptor.forClass(String.class);
        verify(notificationService).sendNotification(
                any(), any(), any(), contentCaptor.capture(), any(), any(), any());
        assertEquals("您的变更申请「迁移到云服务」已审批通过", contentCaptor.getValue());
    }
}
